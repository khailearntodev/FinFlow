package com.finflow.core.wealth.service;

import com.finflow.core.exception.WealthException;
import com.finflow.core.family.domain.User;
import com.finflow.core.wealth.domain.FinancialGoal;
import com.finflow.core.wealth.domain.PersonalAsset;
import com.finflow.core.wealth.dto.FinancialGoalRequest;
import com.finflow.core.wealth.dto.FinancialGoalResponse;
import com.finflow.core.wealth.enums.GoalStatus;
import com.finflow.core.wealth.repository.FinancialGoalRepository;
import com.finflow.core.wealth.repository.PersonalAssetRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class WealthGoalService {
    static final ZoneId VIETNAM_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private final FinancialGoalRepository goalRepository;
    private final PersonalAssetRepository assetRepository;

    LocalDate today() {
        return LocalDate.now(VIETNAM_ZONE);
    }

    @Transactional(readOnly = true)
    public List<FinancialGoalResponse> listGoals(User user) {
        Map<UUID, BigDecimal> assetValues = loadActiveAssetValues(user.getId());
        return goalRepository.findByUserIdOrderByCreatedAtDesc(user.getId()).stream()
                .map(goal -> toResponse(goal, assetValues))
                .toList();
    }

    @Transactional
    public FinancialGoalResponse createGoal(User user, FinancialGoalRequest request) {
        FinancialGoal goal = FinancialGoal.builder().userId(user.getId()).build();
        applyRequest(goal, request);
        FinancialGoal saved = goalRepository.save(goal);
        return toResponse(saved, loadActiveAssetValues(user.getId()));
    }

    @Transactional
    public FinancialGoalResponse updateGoal(User user, UUID goalId, FinancialGoalRequest request) {
        FinancialGoal goal = goalRepository.findByIdAndUserId(goalId, user.getId())
                .orElseThrow(() -> new WealthException("Hong tìm thấy mục tiêu tài chính này đâu ròi!"));
        applyRequest(goal, request);
        FinancialGoal saved = goalRepository.save(goal);
        return toResponse(saved, loadActiveAssetValues(user.getId()));
    }

    @Transactional
    public void deleteGoal(User user, UUID goalId) {
        FinancialGoal goal = goalRepository.findByIdAndUserId(goalId, user.getId())
                .orElseThrow(() -> new WealthException("Hong tìm thấy mục tiêu tài chính này đâu ròi!"));
        goalRepository.delete(goal);
    }

    private void applyRequest(FinancialGoal goal, FinancialGoalRequest request) {
        if (request.getTargetAmount() == null || request.getTargetAmount().signum() <= 0) {
            throw new WealthException("Số tiền mục tiêu phải lớn hơn 0 nha!");
        }
        goal.setName(request.getName().trim());
        goal.setTargetAmount(request.getTargetAmount().setScale(2, RoundingMode.HALF_UP));
        goal.setCurrentSavedAmount(request.getCurrentSavedAmount() != null
                ? request.getCurrentSavedAmount().setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        goal.setMonthlyContribution(request.getMonthlyContribution() != null
                ? request.getMonthlyContribution().setScale(2, RoundingMode.HALF_UP)
                : null);
        goal.setTargetDate(request.getTargetDate());
        goal.setLinkedAssetIdsCsv(serializeUuids(request.getLinkedAssetIds()));
        goal.setStatus(request.getStatus() != null ? request.getStatus() : GoalStatus.IN_PROGRESS);
    }

    private Map<UUID, BigDecimal> loadActiveAssetValues(UUID userId) {
        Map<UUID, BigDecimal> map = new HashMap<>();
        for (PersonalAsset asset : assetRepository.findByUserIdAndArchivedFalse(userId)) {
            map.put(asset.getId(), asset.getCurrentValue() != null ? asset.getCurrentValue() : BigDecimal.ZERO);
        }
        return map;
    }

    private FinancialGoalResponse toResponse(FinancialGoal goal, Map<UUID, BigDecimal> assetValues) {
        List<UUID> linkedIds = parseUuids(goal.getLinkedAssetIdsCsv());
        BigDecimal effectiveSaved;
        if (!linkedIds.isEmpty()) {
            effectiveSaved = linkedIds.stream()
                    .map(id -> assetValues.getOrDefault(id, BigDecimal.ZERO))
                    .reduce(BigDecimal.ZERO, BigDecimal::add)
                    .setScale(2, RoundingMode.HALF_UP);
        } else {
            effectiveSaved = goal.getCurrentSavedAmount().setScale(2, RoundingMode.HALF_UP);
        }

        BigDecimal remaining = goal.getTargetAmount().subtract(effectiveSaved).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
        BigDecimal progressPct = goal.getTargetAmount().signum() > 0
                ? effectiveSaved.multiply(HUNDRED).divide(goal.getTargetAmount(), 1, RoundingMode.HALF_UP).min(HUNDRED)
                : BigDecimal.ZERO.setScale(1, RoundingMode.HALF_UP);

        Integer estimatedMonths = null;
        if (remaining.signum() == 0) {
            estimatedMonths = 0;
        } else if (goal.getMonthlyContribution() != null && goal.getMonthlyContribution().signum() > 0) {
            estimatedMonths = remaining.divide(goal.getMonthlyContribution(), 0, RoundingMode.CEILING).intValue();
        }

        BigDecimal requiredMonthly = null;
        boolean behindSchedule = false;
        if (remaining.signum() > 0 && goal.getTargetDate() != null) {
            long monthsLeft = ChronoUnit.MONTHS.between(today().withDayOfMonth(1), goal.getTargetDate().withDayOfMonth(1));
            long effectiveMonths = Math.max(1, monthsLeft);
            requiredMonthly = remaining.divide(BigDecimal.valueOf(effectiveMonths), 0, RoundingMode.CEILING)
                    .setScale(2, RoundingMode.HALF_UP);
            if (goal.getMonthlyContribution() == null || goal.getMonthlyContribution().compareTo(requiredMonthly) < 0) {
                behindSchedule = true;
            }
        }

        return FinancialGoalResponse.builder()
                .id(goal.getId())
                .name(goal.getName())
                .targetAmount(goal.getTargetAmount())
                .currentSavedAmount(goal.getCurrentSavedAmount())
                .effectiveSavedAmount(effectiveSaved)
                .remainingAmount(remaining)
                .progressPercent(progressPct)
                .monthlyContribution(goal.getMonthlyContribution())
                .targetDate(goal.getTargetDate())
                .estimatedMonthsToGoal(estimatedMonths)
                .requiredMonthly(requiredMonthly)
                .behindSchedule(behindSchedule)
                .linkedAssetIds(linkedIds)
                .status(remaining.signum() == 0 ? GoalStatus.COMPLETED : goal.getStatus())
                .build();
    }

    private static String serializeUuids(List<UUID> ids) {
        if (ids == null || ids.isEmpty()) return null;
        return ids.stream().map(UUID::toString).collect(Collectors.joining(","));
    }

    private static List<UUID> parseUuids(String csv) {
        if (csv == null || csv.isBlank()) return List.of();
        return Arrays.stream(csv.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(UUID::fromString)
                .toList();
    }
}
