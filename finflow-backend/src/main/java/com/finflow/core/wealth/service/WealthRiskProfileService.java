package com.finflow.core.wealth.service;

import com.finflow.core.exception.WealthException;
import com.finflow.core.family.domain.User;
import com.finflow.core.wealth.domain.PersonalAsset;
import com.finflow.core.wealth.domain.WealthRiskProfile;
import com.finflow.core.wealth.dto.RebalancePlanResponse;
import com.finflow.core.wealth.dto.RiskProfileRequest;
import com.finflow.core.wealth.dto.RiskProfileResponse;
import com.finflow.core.wealth.enums.AssetAllocationGroup;
import com.finflow.core.wealth.enums.MascotProfileType;
import com.finflow.core.wealth.repository.PersonalAssetRepository;
import com.finflow.core.wealth.repository.WealthRiskProfileRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class WealthRiskProfileService {
    static final int QUESTION_COUNT = 7;
    static final int MAX_SCORE_PER_QUESTION = 4;
    static final BigDecimal DRIFT_THRESHOLD = BigDecimal.TEN;
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final BigDecimal DEFAULT_REBALANCE_CASH = new BigDecimal("5000000.00");

    private final WealthRiskProfileRepository riskProfileRepository;
    private final PersonalAssetRepository assetRepository;

    @Transactional(readOnly = true)
    public RiskProfileResponse getProfile(User user) {
        WealthRiskProfile profile = riskProfileRepository.findByUserId(user.getId()).orElse(null);
        List<PersonalAsset> assets = assetRepository.findByUserIdAndArchivedFalse(user.getId());
        return buildResponse(profile, assets);
    }

    @Transactional
    public RiskProfileResponse saveProfile(User user, RiskProfileRequest request) {
        WealthRiskProfile profile = riskProfileRepository.findByUserId(user.getId()).orElse(null);

        if (request.getAnswers() != null && !request.getAnswers().isEmpty()) {
            validateAnswers(request.getAnswers());
            int score = computeRiskScore(request.getAnswers());
            MascotProfileType mascot = MascotProfileType.fromScore(score);

            if (profile == null) {
                profile = WealthRiskProfile.builder().userId(user.getId()).build();
            }
            profile.setRiskScore(score);
            profile.setMascotType(mascot);
            profile.setAnswersJson(serializeAnswers(request.getAnswers()));

            if (request.getCustomTargetAllocation() != null && !request.getCustomTargetAllocation().isEmpty()) {
                validateTargetAllocation(request.getCustomTargetAllocation());
                profile.setTargetAllocationJson(serializeAllocation(request.getCustomTargetAllocation()));
            } else {
                profile.setTargetAllocationJson(serializeAllocation(mascot.defaultTargetAllocation()));
            }
        } else {
            if (profile == null) {
                throw new WealthException("Bạn cần hoàn thành 7 câu khảo sát khẩu vị rủi ro trước nha!");
            }
            if (request.getCustomTargetAllocation() != null && !request.getCustomTargetAllocation().isEmpty()) {
                validateTargetAllocation(request.getCustomTargetAllocation());
                profile.setTargetAllocationJson(serializeAllocation(request.getCustomTargetAllocation()));
            }
        }

        if (request.getMonthlyExpenseBaseline() != null) {
            if (request.getMonthlyExpenseBaseline().signum() < 0) {
                throw new WealthException("Mức chi tiêu nền không được âm nha!");
            }
            profile.setMonthlyExpenseBaseline(request.getMonthlyExpenseBaseline().setScale(2, RoundingMode.HALF_UP));
        }

        WealthRiskProfile saved = riskProfileRepository.save(profile);
        List<PersonalAsset> assets = assetRepository.findByUserIdAndArchivedFalse(user.getId());
        return buildResponse(saved, assets);
    }

    @Transactional(readOnly = true)
    public RebalancePlanResponse calculateRebalancePlan(User user, BigDecimal newCash) {
        if (newCash == null || newCash.signum() < 0) {
            throw new WealthException("Số tiền nạp thêm không được âm nha!");
        }
        WealthRiskProfile profile = riskProfileRepository.findByUserId(user.getId())
                .orElseThrow(() -> new WealthException("Hoàn thành khảo sát khẩu vị rủi ro trước để nhận gợi ý tái cân bằng nha!"));
        List<PersonalAsset> assets = assetRepository.findByUserIdAndArchivedFalse(user.getId());
        Map<AssetAllocationGroup, BigDecimal> target = parseAllocation(profile.getTargetAllocationJson(), profile.getMascotType());
        return computeSmartRebalance(assets, target, newCash.setScale(2, RoundingMode.HALF_UP));
    }

    static int computeRiskScore(List<Integer> answers) {
        int sum = answers.stream().mapToInt(Integer::intValue).sum();
        int maxPossible = QUESTION_COUNT * MAX_SCORE_PER_QUESTION;
        return (int) Math.round((sum * 100.0) / maxPossible);
    }

    /**
     * Tái cân bằng thông minh không cần bán tháo:
     * Phân bổ dòng tiền mới (newCash) theo tỷ lệ mức thiếu hụt của từng nhóm so với tỷ trọng mục tiêu.
     */
    static RebalancePlanResponse computeSmartRebalance(
            List<PersonalAsset> assets,
            Map<AssetAllocationGroup, BigDecimal> targetAllocation,
            BigDecimal newCash
    ) {
        Map<AssetAllocationGroup, BigDecimal> currentValues = new EnumMap<>(AssetAllocationGroup.class);
        for (AssetAllocationGroup group : AssetAllocationGroup.values()) {
            currentValues.put(group, BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        }

        BigDecimal totalAssets = BigDecimal.ZERO;
        for (PersonalAsset asset : assets) {
            BigDecimal val = asset.getCurrentValue() != null ? asset.getCurrentValue() : BigDecimal.ZERO;
            AssetAllocationGroup group = asset.getAssetType().getAllocationGroup();
            currentValues.put(group, currentValues.get(group).add(val).setScale(2, RoundingMode.HALF_UP));
            totalAssets = totalAssets.add(val);
        }
        totalAssets = totalAssets.setScale(2, RoundingMode.HALF_UP);
        BigDecimal totalAfter = totalAssets.add(newCash).setScale(2, RoundingMode.HALF_UP);

        Map<AssetAllocationGroup, BigDecimal> deficits = new EnumMap<>(AssetAllocationGroup.class);
        BigDecimal totalDeficit = BigDecimal.ZERO;
        for (AssetAllocationGroup group : AssetAllocationGroup.values()) {
            BigDecimal targetPct = targetAllocation.getOrDefault(group, BigDecimal.ZERO);
            BigDecimal idealValueAfter = totalAfter.multiply(targetPct).divide(HUNDRED, 2, RoundingMode.HALF_UP);
            BigDecimal deficit = idealValueAfter.subtract(currentValues.get(group));
            if (deficit.signum() < 0) {
                deficit = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            }
            deficits.put(group, deficit);
            totalDeficit = totalDeficit.add(deficit);
        }

        Map<AssetAllocationGroup, BigDecimal> allocations = new EnumMap<>(AssetAllocationGroup.class);
        BigDecimal allocatedSum = BigDecimal.ZERO;
        AssetAllocationGroup largestDeficitGroup = null;
        BigDecimal maxDeficit = BigDecimal.ZERO;

        for (AssetAllocationGroup group : AssetAllocationGroup.values()) {
            BigDecimal deficit = deficits.get(group);
            if (deficit.compareTo(maxDeficit) > 0) {
                maxDeficit = deficit;
                largestDeficitGroup = group;
            }
            BigDecimal share = (newCash.signum() > 0 && totalDeficit.signum() > 0)
                    ? newCash.multiply(deficit).divide(totalDeficit, 0, RoundingMode.DOWN).setScale(2, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            allocations.put(group, share);
            allocatedSum = allocatedSum.add(share);
        }

        // Bù phần dư làm tròn vào nhóm thiếu hụt lớn nhất để tổng phân bổ == chính xác newCash
        BigDecimal remainder = newCash.subtract(allocatedSum).setScale(2, RoundingMode.HALF_UP);
        if (remainder.signum() > 0 && largestDeficitGroup != null) {
            allocations.put(largestDeficitGroup, allocations.get(largestDeficitGroup).add(remainder));
        }

        List<RebalancePlanResponse.RebalanceItem> items = new ArrayList<>();
        for (AssetAllocationGroup group : AssetAllocationGroup.values()) {
            BigDecimal currentVal = currentValues.get(group);
            BigDecimal currentPct = percentOf(currentVal, totalAssets);
            BigDecimal targetPct = targetAllocation.getOrDefault(group, BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
            BigDecimal suggested = allocations.get(group);
            BigDecimal projectedPct = percentOf(currentVal.add(suggested), totalAfter);

            items.add(RebalancePlanResponse.RebalanceItem.builder()
                    .group(group)
                    .groupLabel(groupLabel(group))
                    .currentValue(currentVal)
                    .currentPercent(currentPct)
                    .targetPercent(targetPct)
                    .driftPercent(currentPct.subtract(targetPct).setScale(2, RoundingMode.HALF_UP))
                    .suggestedAmount(suggested)
                    .projectedPercent(projectedPct)
                    .build());
        }

        return RebalancePlanResponse.builder()
                .newCash(newCash)
                .totalAfter(totalAfter)
                .items(items)
                .build();
    }

    private RiskProfileResponse buildResponse(WealthRiskProfile profile, List<PersonalAsset> assets) {
        Map<AssetAllocationGroup, BigDecimal> actualValues = new EnumMap<>(AssetAllocationGroup.class);
        for (AssetAllocationGroup g : AssetAllocationGroup.values()) {
            actualValues.put(g, BigDecimal.ZERO);
        }
        BigDecimal totalAssets = BigDecimal.ZERO;
        BigDecimal monthlyContributionSum = BigDecimal.ZERO;
        for (PersonalAsset asset : assets) {
            BigDecimal val = asset.getCurrentValue() != null ? asset.getCurrentValue() : BigDecimal.ZERO;
            actualValues.merge(asset.getAssetType().getAllocationGroup(), val, BigDecimal::add);
            totalAssets = totalAssets.add(val);
            if (asset.getMonthlyContribution() != null && asset.getMonthlyContribution().signum() > 0) {
                monthlyContributionSum = monthlyContributionSum.add(asset.getMonthlyContribution());
            }
        }
        totalAssets = totalAssets.setScale(2, RoundingMode.HALF_UP);
        BigDecimal suggestedMonthlyCash = monthlyContributionSum.signum() > 0
                ? monthlyContributionSum.setScale(2, RoundingMode.HALF_UP)
                : DEFAULT_REBALANCE_CASH;

        Map<AssetAllocationGroup, BigDecimal> actualAllocation = new EnumMap<>(AssetAllocationGroup.class);
        for (AssetAllocationGroup g : AssetAllocationGroup.values()) {
            actualAllocation.put(g, percentOf(actualValues.get(g), totalAssets));
        }

        if (profile == null) {
            return RiskProfileResponse.builder()
                    .configured(false)
                    .riskScore(0)
                    .actualAllocation(actualAllocation)
                    .totalAssets(totalAssets)
                    .suggestedMonthlyCash(suggestedMonthlyCash)
                    .rebalanceNeeded(false)
                    .build();
        }

        MascotProfileType mascot = profile.getMascotType();
        Map<AssetAllocationGroup, BigDecimal> target = parseAllocation(profile.getTargetAllocationJson(), mascot);
        Map<AssetAllocationGroup, BigDecimal> drifts = new EnumMap<>(AssetAllocationGroup.class);
        boolean rebalanceNeeded = false;

        for (AssetAllocationGroup g : AssetAllocationGroup.values()) {
            BigDecimal drift = actualAllocation.get(g).subtract(target.getOrDefault(g, BigDecimal.ZERO))
                    .setScale(2, RoundingMode.HALF_UP);
            drifts.put(g, drift);
            if (totalAssets.signum() > 0 && drift.abs().compareTo(DRIFT_THRESHOLD) >= 0) {
                rebalanceNeeded = true;
            }
        }

        return RiskProfileResponse.builder()
                .configured(true)
                .riskScore(profile.getRiskScore())
                .mascotType(mascot)
                .mascotName(mascot.getMascotName())
                .profileLabel(mascot.getProfileLabel())
                .description(mascot.getDescription())
                .answers(parseAnswers(profile.getAnswersJson()))
                .targetAllocation(target)
                .actualAllocation(actualAllocation)
                .drifts(drifts)
                .rebalanceNeeded(rebalanceNeeded)
                .totalAssets(totalAssets)
                .suggestedMonthlyCash(suggestedMonthlyCash)
                .monthlyExpenseBaseline(profile.getMonthlyExpenseBaseline())
                .defaultRebalancePlan(computeSmartRebalance(assets, target, suggestedMonthlyCash))
                .build();
    }

    private void validateAnswers(List<Integer> answers) {
        if (answers.size() != QUESTION_COUNT) {
            throw new WealthException("Cần trả lời đủ " + QUESTION_COUNT + " câu khảo sát nha!");
        }
        for (Integer a : answers) {
            if (a == null || a < 0 || a > MAX_SCORE_PER_QUESTION) {
                throw new WealthException("Đáp án khảo sát không hợp lệ nha!");
            }
        }
    }

    private void validateTargetAllocation(Map<AssetAllocationGroup, BigDecimal> map) {
        BigDecimal sum = BigDecimal.ZERO;
        for (AssetAllocationGroup g : AssetAllocationGroup.values()) {
            BigDecimal val = map.getOrDefault(g, BigDecimal.ZERO);
            if (val.signum() < 0 || val.compareTo(HUNDRED) > 0) {
                throw new WealthException("Tỷ trọng từng nhóm phải nằm trong khoảng 0% đến 100% nha!");
            }
            sum = sum.add(val);
        }
        if (sum.subtract(HUNDRED).abs().compareTo(new BigDecimal("0.01")) > 0) {
            throw new WealthException("Tổng tỷ trọng 4 nhóm mục tiêu phải bằng đúng 100% nha (hiện tại là "
                    + sum.stripTrailingZeros().toPlainString() + "%)!");
        }
    }

    private String serializeAnswers(List<Integer> answers) {
        return answers.stream().map(String::valueOf).collect(Collectors.joining(","));
    }

    private List<Integer> parseAnswers(String raw) {
        if (raw == null || raw.isBlank()) return List.of();
        return Arrays.stream(raw.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(Integer::parseInt)
                .toList();
    }

    private String serializeAllocation(Map<AssetAllocationGroup, BigDecimal> map) {
        return Arrays.stream(AssetAllocationGroup.values())
                .map(g -> g.name() + "=" + map.getOrDefault(g, BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP).toPlainString())
                .collect(Collectors.joining(";"));
    }

    private Map<AssetAllocationGroup, BigDecimal> parseAllocation(String raw, MascotProfileType fallbackMascot) {
        if (raw == null || raw.isBlank()) {
            return fallbackMascot.defaultTargetAllocation();
        }
        Map<AssetAllocationGroup, BigDecimal> result = new EnumMap<>(AssetAllocationGroup.class);
        for (String pair : raw.split(";")) {
            String[] parts = pair.split("=");
            if (parts.length == 2) {
                try {
                    result.put(AssetAllocationGroup.valueOf(parts[0].trim()), new BigDecimal(parts[1].trim()));
                } catch (IllegalArgumentException ignored) {
                    // Ignore malformed entry
                }
            }
        }
        if (result.size() != AssetAllocationGroup.values().length) {
            return fallbackMascot.defaultTargetAllocation();
        }
        return result;
    }

    private static BigDecimal percentOf(BigDecimal part, BigDecimal whole) {
        if (whole == null || whole.signum() <= 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return part.multiply(HUNDRED).divide(whole, 2, RoundingMode.HALF_UP);
    }

    private static String groupLabel(AssetAllocationGroup group) {
        return switch (group) {
            case DEFENSIVE -> "Phòng thủ (Tiền mặt & Tiết kiệm)";
            case INCOME_HEDGE -> "Thu nhập & Trú ẩn (Vàng & Trái phiếu)";
            case GROWTH -> "Tăng trưởng (Cổ phiếu & Quỹ)";
            case ALTERNATIVE -> "Thay thế (BĐS, Crypto & Khác)";
        };
    }
}
