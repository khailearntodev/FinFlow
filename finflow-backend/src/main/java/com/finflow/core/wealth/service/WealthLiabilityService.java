package com.finflow.core.wealth.service;

import com.finflow.core.exception.WealthException;
import com.finflow.core.family.domain.User;
import com.finflow.core.wealth.domain.PersonalLiability;
import com.finflow.core.wealth.dto.LiabilityRequest;
import com.finflow.core.wealth.dto.LiabilityResponse;
import com.finflow.core.wealth.enums.LiabilityType;
import com.finflow.core.wealth.repository.PersonalLiabilityRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class WealthLiabilityService {
    private final PersonalLiabilityRepository liabilityRepository;
    private final WealthAssetService wealthAssetService;

    @Transactional(readOnly = true)
    public List<LiabilityResponse> listLiabilities(User user) {
        return liabilityRepository.findByUserIdOrderByRemainingBalanceDesc(user.getId()).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public LiabilityResponse createLiability(User user, LiabilityRequest request) {
        PersonalLiability entity = PersonalLiability.builder().userId(user.getId()).build();
        applyRequest(entity, request);
        PersonalLiability saved = liabilityRepository.save(entity);
        wealthAssetService.refreshSnapshot(user.getId());
        return toResponse(saved);
    }

    @Transactional
    public LiabilityResponse updateLiability(User user, UUID id, LiabilityRequest request) {
        PersonalLiability entity = findOwned(user, id);
        applyRequest(entity, request);
        PersonalLiability saved = liabilityRepository.save(entity);
        wealthAssetService.refreshSnapshot(user.getId());
        return toResponse(saved);
    }

    @Transactional
    public LiabilityResponse recordPayment(User user, UUID id, BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) {
            throw new WealthException("Số tiền trả nợ phải lớn hơn 0 nha!");
        }
        PersonalLiability entity = findOwned(user, id);
        BigDecimal nextBalance = entity.getRemainingBalance().subtract(amount).max(BigDecimal.ZERO)
                .setScale(2, RoundingMode.HALF_UP);
        entity.setRemainingBalance(nextBalance);
        PersonalLiability saved = liabilityRepository.save(entity);
        wealthAssetService.refreshSnapshot(user.getId());
        return toResponse(saved);
    }

    @Transactional
    public void deleteLiability(User user, UUID id) {
        PersonalLiability entity = findOwned(user, id);
        liabilityRepository.delete(entity);
        wealthAssetService.refreshSnapshot(user.getId());
    }

    private PersonalLiability findOwned(User user, UUID id) {
        return liabilityRepository.findByIdAndUserId(id, user.getId())
                .orElseThrow(() -> new WealthException("Hong tìm thấy khoản nợ này đâu ròi!"));
    }

    private void applyRequest(PersonalLiability entity, LiabilityRequest request) {
        entity.setName(request.getName().trim());
        entity.setLender(request.getLender() != null && !request.getLender().isBlank() ? request.getLender().trim() : null);
        entity.setLiabilityType(request.getLiabilityType() != null ? request.getLiabilityType() : LiabilityType.OTHER);
        entity.setRemainingBalance(request.getRemainingBalance().setScale(2, RoundingMode.HALF_UP));
        entity.setAnnualInterestRate(request.getAnnualInterestRate() != null
                ? request.getAnnualInterestRate().setScale(3, RoundingMode.HALF_UP) : null);
        entity.setMonthlyPayment(request.getMonthlyPayment() != null
                ? request.getMonthlyPayment().setScale(2, RoundingMode.HALF_UP) : null);
        entity.setDueDayOfMonth(request.getDueDayOfMonth());
        entity.setRemindByEmail(request.getRemindByEmail() == null || request.getRemindByEmail());
        entity.setRemindDaysBefore(request.getRemindDaysBefore() != null ? request.getRemindDaysBefore() : 3);
        entity.setReminderTime(request.getReminderTime() != null && !request.getReminderTime().isBlank()
                ? request.getReminderTime().trim()
                : "08:00");
        entity.setEndDate(request.getEndDate());
        entity.setNotes(request.getNotes() != null && !request.getNotes().isBlank() ? request.getNotes().trim() : null);
    }

    private LiabilityResponse toResponse(PersonalLiability entity) {
        return LiabilityResponse.builder()
                .id(entity.getId())
                .name(entity.getName())
                .lender(entity.getLender())
                .liabilityType(entity.getLiabilityType())
                .remainingBalance(entity.getRemainingBalance())
                .annualInterestRate(entity.getAnnualInterestRate())
                .monthlyPayment(entity.getMonthlyPayment())
                .dueDayOfMonth(entity.getDueDayOfMonth())
                .remindByEmail(entity.isRemindByEmail())
                .remindDaysBefore(entity.getRemindDaysBefore() != null ? entity.getRemindDaysBefore() : 3)
                .reminderTime(entity.getReminderTime() != null ? entity.getReminderTime() : "08:00")
                .endDate(entity.getEndDate())
                .notes(entity.getNotes())
                .build();
    }
}
