package com.finflow.core.wealth.service;

import com.finflow.core.exception.WealthException;
import com.finflow.core.family.domain.User;
import com.finflow.core.wealth.domain.AssetTransaction;
import com.finflow.core.wealth.domain.NetWorthSnapshot;
import com.finflow.core.wealth.domain.PersonalAsset;
import com.finflow.core.wealth.domain.PersonalLiability;
import com.finflow.core.wealth.dto.AssetRequest;
import com.finflow.core.wealth.dto.AssetResponse;
import com.finflow.core.wealth.dto.AssetTransactionRequest;
import com.finflow.core.wealth.dto.AssetTransactionResponse;
import com.finflow.core.wealth.dto.WealthOverviewResponse;
import com.finflow.core.wealth.enums.AssetAllocationGroup;
import com.finflow.core.wealth.enums.AssetTransactionType;
import com.finflow.core.wealth.enums.AssetType;
import com.finflow.core.wealth.repository.AssetTransactionRepository;
import com.finflow.core.wealth.repository.NetWorthSnapshotRepository;
import com.finflow.core.wealth.repository.PersonalAssetRepository;
import com.finflow.core.wealth.repository.PersonalLiabilityRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class WealthAssetService {
    static final ZoneId VIETNAM_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final int TOP_ASSET_LIMIT = 5;
    private static final int HISTORY_MONTHS = 12;

    private final PersonalAssetRepository assetRepository;
    private final AssetTransactionRepository transactionRepository;
    private final NetWorthSnapshotRepository snapshotRepository;
    private final PersonalLiabilityRepository liabilityRepository;

    LocalDate today() {
        return LocalDate.now(VIETNAM_ZONE);
    }

    // ---------------------------------------------------------------- Assets CRUD

    @Transactional
    public AssetResponse createAsset(User user, AssetRequest request) {
        validateRequest(request);

        PersonalAsset asset = PersonalAsset.builder().userId(user.getId()).build();
        applyRequest(asset, request, null);
        PersonalAsset saved = assetRepository.save(asset);

        recordLedger(saved, AssetTransactionType.INITIAL, saved.getCurrentValue(), today(), "Khởi tạo tài sản");
        refreshSnapshot(user.getId());
        return toResponse(saved);
    }

    @Transactional
    public AssetResponse updateAsset(User user, UUID assetId, AssetRequest request) {
        validateRequest(request);

        PersonalAsset asset = findOwned(user, assetId);
        ensureNotArchived(asset);

        BigDecimal previousValue = asset.getCurrentValue();
        applyRequest(asset, request, asset.getCostBasis());
        PersonalAsset saved = assetRepository.save(asset);

        BigDecimal delta = saved.getCurrentValue().subtract(previousValue);
        if (delta.signum() != 0) {
            recordLedger(saved, AssetTransactionType.REVALUE, delta, today(), "Điều chỉnh khi chỉnh sửa tài sản");
        }
        refreshSnapshot(user.getId());
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<AssetResponse> listAssets(User user, AssetType type, boolean includeArchived) {
        return assetRepository.findByUserId(user.getId()).stream()
                .filter(asset -> includeArchived || !asset.isArchived())
                .filter(asset -> type == null || asset.getAssetType() == type)
                .sorted(Comparator.comparing(PersonalAsset::getCurrentValue).reversed())
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public void deleteAsset(User user, UUID assetId, boolean permanent) {
        PersonalAsset asset = findOwned(user, assetId);

        if (permanent) {
            transactionRepository.deleteByAssetIdAndUserId(asset.getId(), user.getId());
            assetRepository.delete(asset);
        } else {
            asset.setArchived(true);
            assetRepository.save(asset);
        }
        refreshSnapshot(user.getId());
    }

    @Transactional
    public AssetResponse restoreAsset(User user, UUID assetId) {
        PersonalAsset asset = findOwned(user, assetId);
        asset.setArchived(false);
        PersonalAsset saved = assetRepository.save(asset);
        refreshSnapshot(user.getId());
        return toResponse(saved);
    }

    // ---------------------------------------------------------------- Transactions

    @Transactional
    public AssetResponse recordTransaction(User user, UUID assetId, AssetTransactionRequest request) {
        PersonalAsset asset = findOwned(user, assetId);
        ensureNotArchived(asset);

        AssetTransactionType type = request.getType();
        if (type == null || type == AssetTransactionType.INITIAL) {
            throw new WealthException("Thao tác này hong dùng được nha, chọn Nạp thêm, Rút bớt, Cập nhật giá hoặc Nhận lãi giúp mình!");
        }

        BigDecimal amount = money(request.getAmount());
        BigDecimal quantityDelta = request.getQuantityDelta() != null
                ? request.getQuantityDelta().setScale(4, RoundingMode.HALF_UP)
                : null;
        LocalDate date = resolveTransactionDate(request.getTransactionDate());
        BigDecimal value = asset.getCurrentValue();
        BigDecimal delta;

        switch (type) {
            case DEPOSIT -> {
                requirePositive(amount);
                BigDecimal nextValue = value.add(amount);
                asset.setCostBasis(asset.getCostBasis().add(amount));
                asset.setCurrentValue(nextValue);
                if (quantityDelta != null && quantityDelta.signum() > 0) {
                    BigDecimal nextQty = (asset.getQuantity() != null ? asset.getQuantity() : BigDecimal.ZERO)
                            .add(quantityDelta)
                            .setScale(4, RoundingMode.HALF_UP);
                    asset.setQuantity(nextQty);
                    if (asset.getUnitPrice() != null && nextQty.signum() > 0) {
                        asset.setUnitPrice(nextValue.divide(nextQty, 4, RoundingMode.HALF_UP));
                    }
                }
                delta = amount;
            }
            case WITHDRAW -> {
                requirePositive(amount);
                if (amount.compareTo(value) > 0) {
                    throw new WealthException("Rút nhiều hơn số đang có á, kiểm tra lại số tiền giúp mình nha!");
                }
                BigDecimal remainingValue = value.subtract(amount);
                BigDecimal currentQty = asset.getQuantity() != null ? asset.getQuantity() : BigDecimal.ZERO;
                if (remainingValue.signum() > 0 && quantityDelta != null && quantityDelta.signum() > 0
                        && quantityDelta.compareTo(currentQty) > 0) {
                    throw new WealthException("Số lượng rút lớn hơn số lượng đang có ròi nha!");
                }
                BigDecimal remainingCost = remainingValue.signum() == 0
                        ? BigDecimal.ZERO.setScale(2)
                        : asset.getCostBasis().multiply(remainingValue).divide(value, 2, RoundingMode.HALF_UP);
                asset.setCostBasis(remainingCost);
                asset.setCurrentValue(remainingValue);
                if (remainingValue.signum() == 0) {
                    asset.setQuantity(BigDecimal.ZERO.setScale(4));
                } else if (quantityDelta != null && quantityDelta.signum() > 0) {
                    BigDecimal nextQty = currentQty.subtract(quantityDelta).setScale(4, RoundingMode.HALF_UP);
                    asset.setQuantity(nextQty);
                    if (asset.getUnitPrice() != null && nextQty.signum() > 0) {
                        asset.setUnitPrice(remainingValue.divide(nextQty, 4, RoundingMode.HALF_UP));
                    }
                }
                delta = amount.negate();
            }
            case REVALUE -> {
                delta = amount.subtract(value);
                if (delta.signum() == 0) {
                    throw new WealthException("Giá trị mới trùng giá trị hiện tại ròi, hong cần cập nhật nha!");
                }
                asset.setCurrentValue(amount);
                if (asset.getUnitPrice() != null && asset.getQuantity() != null && asset.getQuantity().signum() > 0) {
                    asset.setUnitPrice(amount.divide(asset.getQuantity(), 4, RoundingMode.HALF_UP));
                }
            }
            case INTEREST -> {
                requirePositive(amount);
                asset.setCurrentValue(value.add(amount));
                delta = amount;
            }
            default -> throw new WealthException("Loại thao tác hong hợp lệ nha!");
        }

        PersonalAsset saved = assetRepository.save(asset);
        recordLedger(saved, type, delta, date, trimToNull(request.getNote()));
        refreshSnapshot(user.getId());
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<AssetTransactionResponse> listTransactions(User user, UUID assetId) {
        PersonalAsset asset = findOwned(user, assetId);
        return transactionRepository
                .findByAssetIdAndUserIdOrderByTransactionDateDescCreatedAtDesc(asset.getId(), user.getId())
                .stream()
                .map(tx -> AssetTransactionResponse.builder()
                        .id(tx.getId())
                        .assetId(tx.getAssetId())
                        .type(tx.getType())
                        .amountDelta(tx.getAmountDelta())
                        .valueAfter(tx.getValueAfter())
                        .transactionDate(tx.getTransactionDate())
                        .note(tx.getNote())
                        .createdAt(tx.getCreatedAt())
                        .build())
                .toList();
    }

    // ---------------------------------------------------------------- Overview

    @Transactional(readOnly = true)
    public WealthOverviewResponse getOverview(User user) {
        List<PersonalAsset> assets = assetRepository.findByUserIdAndArchivedFalse(user.getId());

        BigDecimal totalAssets = sum(assets, PersonalAsset::getCurrentValue);
        BigDecimal totalCost = sum(assets, PersonalAsset::getCostBasis);
        BigDecimal profitLoss = totalAssets.subtract(totalCost);
        BigDecimal totalLiabilities = sumLiabilities(user.getId());
        BigDecimal netWorth = totalAssets.subtract(totalLiabilities);
        BigDecimal debtToAssetRatio = percentOf(totalLiabilities, totalAssets);
        BigDecimal liquidAssets = assets.stream()
                .filter(a -> a.getLiquidityLevel() == com.finflow.core.wealth.enums.LiquidityLevel.HIGH)
                .map(PersonalAsset::getCurrentValue)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        Map<AssetType, List<PersonalAsset>> byType = new EnumMap<>(AssetType.class);
        Map<AssetAllocationGroup, List<PersonalAsset>> byGroup = new EnumMap<>(AssetAllocationGroup.class);
        for (PersonalAsset asset : assets) {
            byType.computeIfAbsent(asset.getAssetType(), key -> new ArrayList<>()).add(asset);
            byGroup.computeIfAbsent(asset.getAssetType().getAllocationGroup(), key -> new ArrayList<>()).add(asset);
        }

        List<AssetResponse> topAssets = assets.stream()
                .sorted(Comparator.comparing(PersonalAsset::getCurrentValue).reversed())
                .limit(TOP_ASSET_LIMIT)
                .map(this::toResponse)
                .toList();

        LocalDate today = today();
        List<AssetResponse> upcomingMaturities = assets.stream()
                .filter(asset -> asset.getMaturityDate() != null
                        && ChronoUnit.DAYS.between(today, asset.getMaturityDate()) <= 7)
                .sorted(Comparator.comparing(PersonalAsset::getMaturityDate))
                .map(this::toResponse)
                .toList();

        return WealthOverviewResponse.builder()
                .totalAssets(totalAssets)
                .totalCostBasis(totalCost)
                .profitLoss(profitLoss)
                .profitLossPercent(percentOf(profitLoss, totalCost))
                .totalLiabilities(totalLiabilities)
                .netWorth(netWorth)
                .debtToAssetRatio(debtToAssetRatio)
                .liquidAssets(liquidAssets)
                .assetCount(assets.size())
                .byType(buildSlices(byType, totalAssets))
                .byGroup(buildSlices(byGroup, totalAssets))
                .history(buildHistory(user.getId(), totalAssets, totalLiabilities, netWorth))
                .topAssets(topAssets)
                .upcomingMaturities(upcomingMaturities)
                .build();
    }

    // ---------------------------------------------------------------- Internals

    private PersonalAsset findOwned(User user, UUID assetId) {
        return assetRepository.findByIdAndUserId(assetId, user.getId())
                .orElseThrow(() -> new WealthException("Hong tìm thấy tài sản này đâu ròi, có thể đã bị xóa hoặc không phải của bạn nha!"));
    }

    private void ensureNotArchived(PersonalAsset asset) {
        if (asset.isArchived()) {
            throw new WealthException("Tài sản này đã được lưu trữ, khôi phục lại rồi hẵng chỉnh sửa nha!");
        }
    }

    private void validateRequest(AssetRequest request) {
        if (request.getName() == null || request.getName().isBlank()) {
            throw new WealthException("Đặt tên cho tài sản nha, để trống hong được đâu!");
        }
        if (request.getAssetType() == null) {
            throw new WealthException("Chọn loại tài sản giúp mình nha!");
        }
        if (request.getCurrentValue() == null || request.getCurrentValue().signum() < 0) {
            throw new WealthException("Giá trị hiện tại phải từ 0 trở lên nha!");
        }
        if (request.getStartDate() != null && request.getMaturityDate() != null
                && request.getMaturityDate().isBefore(request.getStartDate())) {
            throw new WealthException("Ngày đáo hạn phải sau ngày bắt đầu nha!");
        }
        if (request.getTermMonths() != null && request.getTermMonths() < 0) {
            throw new WealthException("Kỳ hạn hong được âm nha!");
        }
    }

    private void applyRequest(PersonalAsset asset, AssetRequest request, BigDecimal fallbackCost) {
        BigDecimal value = money(request.getCurrentValue());
        BigDecimal cost;
        if (request.getAssetType() == AssetType.CASH) {
            cost = value;
        } else if (request.getCostBasis() != null) {
            cost = money(request.getCostBasis());
        } else {
            cost = fallbackCost != null ? fallbackCost : value;
        }

        asset.setName(request.getName().trim());
        asset.setAssetType(request.getAssetType());
        asset.setInstitution(trimToNull(request.getInstitution()));
        asset.setSymbol(normalizeSymbol(request.getSymbol()));
        asset.setQuantity(request.getQuantity() != null
                ? request.getQuantity().setScale(4, RoundingMode.HALF_UP)
                : BigDecimal.ONE.setScale(4));
        asset.setUnit(trimToNull(request.getUnit()));
        asset.setUnitPrice(request.getUnitPrice() != null
                ? request.getUnitPrice().setScale(4, RoundingMode.HALF_UP)
                : null);
        asset.setCurrentValue(value);
        asset.setCostBasis(cost);
        asset.setAnnualInterestRate(rate(request.getAnnualInterestRate()));
        asset.setExpectedReturnRate(rate(request.getExpectedReturnRate()));
        asset.setMonthlyContribution(request.getMonthlyContribution() != null ? money(request.getMonthlyContribution()) : null);
        asset.setLiquidityLevel(request.getLiquidityLevel() != null
                ? request.getLiquidityLevel()
                : request.getAssetType().getDefaultLiquidity());
        asset.setTermMonths(request.getTermMonths());
        asset.setStartDate(request.getStartDate());
        asset.setMaturityDate(request.getMaturityDate());
        asset.setAutoRenew(Boolean.TRUE.equals(request.getAutoRenew()));
        asset.setNotes(trimToNull(request.getNotes()));
    }

    private void recordLedger(PersonalAsset asset, AssetTransactionType type, BigDecimal delta, LocalDate date, String note) {
        transactionRepository.save(AssetTransaction.builder()
                .assetId(asset.getId())
                .userId(asset.getUserId())
                .type(type)
                .amountDelta(delta)
                .valueAfter(asset.getCurrentValue())
                .transactionDate(date)
                .note(note)
                .build());
    }

    private LocalDate resolveTransactionDate(LocalDate requested) {
        LocalDate today = today();
        if (requested == null) {
            return today;
        }
        if (requested.isAfter(today)) {
            throw new WealthException("Ngày giao dịch hong được ở tương lai nha!");
        }
        return requested;
    }

    /** Ghi/cập nhật mốc tài sản ròng của tháng hiện tại (giờ Việt Nam). */
    public void refreshSnapshot(UUID userId) {
        List<PersonalAsset> active = assetRepository.findByUserIdAndArchivedFalse(userId);
        LocalDate today = today();

        NetWorthSnapshot snapshot = snapshotRepository
                .findByUserIdAndSnapshotYearAndSnapshotMonth(userId, today.getYear(), today.getMonthValue())
                .orElse(null);

        BigDecimal totalAssets = sum(active, PersonalAsset::getCurrentValue);
        BigDecimal totalLiabilities = sumLiabilities(userId);

        if (snapshot == null && active.isEmpty() && totalLiabilities.signum() == 0) {
            return;
        }
        if (snapshot == null) {
            snapshot = NetWorthSnapshot.builder()
                    .userId(userId)
                    .snapshotYear(today.getYear())
                    .snapshotMonth(today.getMonthValue())
                    .build();
        }

        snapshot.setTotalAssets(totalAssets);
        snapshot.setTotalLiabilities(totalLiabilities);
        snapshot.setNetWorth(totalAssets.subtract(totalLiabilities));
        snapshot.setBreakdownJson(buildBreakdownJson(active));
        snapshotRepository.save(snapshot);
    }

    private BigDecimal sumLiabilities(UUID userId) {
        if (liabilityRepository == null) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        List<PersonalLiability> liabilities = liabilityRepository.findByUserIdOrderByRemainingBalanceDesc(userId);
        if (liabilities == null || liabilities.isEmpty()) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return liabilities.stream()
                .map(PersonalLiability::getRemainingBalance)
                .filter(b -> b != null && b.signum() > 0)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
    }

    private String buildBreakdownJson(List<PersonalAsset> assets) {
        Map<AssetType, BigDecimal> totals = new EnumMap<>(AssetType.class);
        for (PersonalAsset asset : assets) {
            totals.merge(asset.getAssetType(), asset.getCurrentValue(), BigDecimal::add);
        }
        StringBuilder json = new StringBuilder("{");
        boolean first = true;
        for (Map.Entry<AssetType, BigDecimal> entry : totals.entrySet()) {
            if (!first) {
                json.append(',');
            }
            json.append('"').append(entry.getKey().name()).append("\":\"")
                    .append(entry.getValue().toPlainString()).append('"');
            first = false;
        }
        return json.append('}').toString();
    }

    private List<WealthOverviewResponse.NetWorthPoint> buildHistory(
            UUID userId, BigDecimal totalAssets, BigDecimal totalLiabilities, BigDecimal netWorth) {
        List<NetWorthSnapshot> stored = new ArrayList<>(
                snapshotRepository.findTop12ByUserIdOrderBySnapshotYearDescSnapshotMonthDesc(userId));
        stored.sort(Comparator.comparing(NetWorthSnapshot::getSnapshotYear)
                .thenComparing(NetWorthSnapshot::getSnapshotMonth));

        List<WealthOverviewResponse.NetWorthPoint> points = new ArrayList<>();
        LocalDate today = today();
        boolean hasCurrentMonth = false;

        for (NetWorthSnapshot snapshot : stored) {
            boolean isCurrent = snapshot.getSnapshotYear() == today.getYear()
                    && snapshot.getSnapshotMonth() == today.getMonthValue();
            hasCurrentMonth = hasCurrentMonth || isCurrent;
            points.add(WealthOverviewResponse.NetWorthPoint.builder()
                    .year(snapshot.getSnapshotYear())
                    .month(snapshot.getSnapshotMonth())
                    .totalAssets(isCurrent ? totalAssets : snapshot.getTotalAssets())
                    .totalLiabilities(isCurrent ? totalLiabilities : snapshot.getTotalLiabilities())
                    .netWorth(isCurrent ? netWorth : snapshot.getNetWorth())
                    .build());
        }

        if (!hasCurrentMonth && totalAssets.signum() > 0) {
            points.add(WealthOverviewResponse.NetWorthPoint.builder()
                    .year(today.getYear())
                    .month(today.getMonthValue())
                    .totalAssets(totalAssets)
                    .totalLiabilities(totalLiabilities)
                    .netWorth(netWorth)
                    .build());
        }

        int excess = points.size() - HISTORY_MONTHS;
        return excess > 0 ? new ArrayList<>(points.subList(excess, points.size())) : points;
    }

    private <K> List<WealthOverviewResponse.AllocationSlice> buildSlices(
            Map<K, List<PersonalAsset>> grouped, BigDecimal totalAssets) {
        List<WealthOverviewResponse.AllocationSlice> slices = new ArrayList<>();
        for (Map.Entry<K, List<PersonalAsset>> entry : grouped.entrySet()) {
            BigDecimal value = sum(entry.getValue(), PersonalAsset::getCurrentValue);
            slices.add(WealthOverviewResponse.AllocationSlice.builder()
                    .key(entry.getKey().toString())
                    .value(value)
                    .percent(percentOf(value, totalAssets))
                    .count(entry.getValue().size())
                    .build());
        }
        slices.sort(Comparator.comparing(WealthOverviewResponse.AllocationSlice::getValue).reversed());
        return slices;
    }

    AssetResponse toResponse(PersonalAsset asset) {
        BigDecimal profitLoss = asset.getCurrentValue().subtract(asset.getCostBasis());
        Long daysToMaturity = asset.getMaturityDate() != null
                ? ChronoUnit.DAYS.between(today(), asset.getMaturityDate())
                : null;

        return AssetResponse.builder()
                .id(asset.getId())
                .name(asset.getName())
                .assetType(asset.getAssetType())
                .allocationGroup(asset.getAssetType().getAllocationGroup())
                .institution(asset.getInstitution())
                .symbol(asset.getSymbol())
                .quantity(asset.getQuantity())
                .unit(asset.getUnit())
                .unitPrice(asset.getUnitPrice())
                .priceUpdatedAt(asset.getPriceUpdatedAt())
                .costBasis(asset.getCostBasis())
                .currentValue(asset.getCurrentValue())
                .profitLoss(profitLoss)
                .profitLossPercent(percentOf(profitLoss, asset.getCostBasis()))
                .annualInterestRate(asset.getAnnualInterestRate())
                .expectedReturnRate(asset.getExpectedReturnRate())
                .monthlyContribution(asset.getMonthlyContribution())
                .liquidityLevel(asset.getLiquidityLevel())
                .termMonths(asset.getTermMonths())
                .startDate(asset.getStartDate())
                .maturityDate(asset.getMaturityDate())
                .daysToMaturity(daysToMaturity)
                .autoRenew(asset.isAutoRenew())
                .notes(asset.getNotes())
                .archived(asset.isArchived())
                .createdAt(asset.getCreatedAt())
                .updatedAt(asset.getUpdatedAt())
                .build();
    }

    private static BigDecimal sum(List<PersonalAsset> assets, java.util.function.Function<PersonalAsset, BigDecimal> getter) {
        return assets.stream()
                .map(getter)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
    }

    private static BigDecimal percentOf(BigDecimal part, BigDecimal whole) {
        if (whole == null || whole.signum() <= 0) {
            return BigDecimal.ZERO.setScale(2);
        }
        return part.multiply(HUNDRED).divide(whole, 2, RoundingMode.HALF_UP);
    }

    private static BigDecimal money(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    private static BigDecimal rate(BigDecimal value) {
        return value != null ? value.setScale(3, RoundingMode.HALF_UP) : null;
    }

    private static void requirePositive(BigDecimal amount) {
        if (amount.signum() <= 0) {
            throw new WealthException("Số tiền phải lớn hơn 0 nha!");
        }
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static String normalizeSymbol(String value) {
        String trimmed = trimToNull(value);
        return trimmed == null ? null : trimmed.toUpperCase();
    }
}
