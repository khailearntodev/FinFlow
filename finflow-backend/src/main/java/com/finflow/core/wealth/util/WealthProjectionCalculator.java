package com.finflow.core.wealth.util;

import com.finflow.core.wealth.domain.PersonalAsset;
import com.finflow.core.wealth.dto.ProjectionRequest;
import com.finflow.core.wealth.dto.ProjectionResponse;
import com.finflow.core.wealth.enums.AssetType;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Bộ tính toán mô hình tăng tiến tài sản theo đặc thù từng loại tài sản:
 * - Nhóm lãi cố định (SAVINGS, BOND): tính bằng công thức lãi kép hàng tháng chuẩn xác.
 * - Nhóm biến động (GOLD, STOCK, MUTUAL_FUND, REAL_ESTATE, CRYPTO, OTHER): mô phỏng 3 kịch bản Thận trọng / Cơ sở / Lạc quan.
 * - Quy đổi sức mua thực trừ lạm phát: realValue(t) = nominalValue(t) / (1 + inflationRate)^t.
 */
public final class WealthProjectionCalculator {

    private WealthProjectionCalculator() {
    }

    private record ReturnBand(double conservative, double base, double optimistic) {}

    private static final Map<AssetType, ReturnBand> DEFAULT_BANDS = new EnumMap<>(AssetType.class);

    static {
        DEFAULT_BANDS.put(AssetType.CASH, new ReturnBand(0.0, 0.0, 0.5));
        DEFAULT_BANDS.put(AssetType.SAVINGS, new ReturnBand(4.5, 5.5, 6.5));
        DEFAULT_BANDS.put(AssetType.BOND, new ReturnBand(6.5, 7.5, 8.5));
        DEFAULT_BANDS.put(AssetType.GOLD, new ReturnBand(3.0, 6.5, 10.0));
        DEFAULT_BANDS.put(AssetType.STOCK, new ReturnBand(5.0, 10.0, 15.0));
        DEFAULT_BANDS.put(AssetType.MUTUAL_FUND, new ReturnBand(5.5, 9.0, 13.0));
        DEFAULT_BANDS.put(AssetType.REAL_ESTATE, new ReturnBand(4.0, 7.0, 11.0));
        DEFAULT_BANDS.put(AssetType.CRYPTO, new ReturnBand(-5.0, 12.0, 25.0));
        DEFAULT_BANDS.put(AssetType.OTHER, new ReturnBand(2.0, 5.0, 8.0));
    }

    public static ProjectionResponse calculate(List<PersonalAsset> activeAssets, ProjectionRequest request) {
        int years = Math.max(0, Math.min(30, request.getYears()));
        double extraMonthly = request.getExtraMonthlyContribution() != null
                ? Math.max(0.0, request.getExtraMonthlyContribution().doubleValue())
                : 0.0;
        double inflationPct = request.getInflationRate() != null
                ? Math.max(0.0, request.getInflationRate().doubleValue())
                : 4.0;
        Map<AssetType, BigDecimal> customReturns = request.getCustomReturns();

        List<PersonalAsset> assets = activeAssets != null ? activeAssets : List.of();
        double totalCurrent = assets.stream()
                .mapToDouble(a -> a.getCurrentValue() != null ? a.getCurrentValue().doubleValue() : 0.0)
                .sum();

        List<ProjectionResponse.ProjectionPoint> points = new ArrayList<>();
        Map<String, BigDecimal> finalBreakdown = new LinkedHashMap<>();

        for (int year = 0; year <= years; year++) {
            double principal = 0.0;
            double conservative = 0.0;
            double base = 0.0;
            double optimistic = 0.0;

            if (assets.isEmpty()) {
                principal = extraMonthly * 12.0 * year;
                conservative = futureValue(0.0, extraMonthly, 4.0, year);
                base = futureValue(0.0, extraMonthly, 7.0, year);
                optimistic = futureValue(0.0, extraMonthly, 10.0, year);
            } else {
                for (PersonalAsset asset : assets) {
                    double pv = asset.getCurrentValue() != null ? asset.getCurrentValue().doubleValue() : 0.0;
                    double ownMonthly = asset.getMonthlyContribution() != null
                            ? Math.max(0.0, asset.getMonthlyContribution().doubleValue())
                            : 0.0;
                    double weight = totalCurrent > 0 ? (pv / totalCurrent) : (1.0 / assets.size());
                    double monthlyPmt = ownMonthly + (extraMonthly * weight);

                    ReturnBand band = resolveBand(asset, customReturns);

                    double assetPrincipal = pv + monthlyPmt * 12.0 * year;
                    double assetCons = futureValue(pv, monthlyPmt, band.conservative(), year);
                    double assetBase = futureValue(pv, monthlyPmt, band.base(), year);
                    double assetOpt = futureValue(pv, monthlyPmt, band.optimistic(), year);

                    principal += assetPrincipal;
                    conservative += assetCons;
                    base += assetBase;
                    optimistic += assetOpt;

                    if (year == years) {
                        String key = asset.getAssetType().name();
                        finalBreakdown.merge(key, toMoney(assetBase), BigDecimal::add);
                    }
                }
            }

            double discountFactor = Math.pow(1.0 + inflationPct / 100.0, year);
            points.add(ProjectionResponse.ProjectionPoint.builder()
                    .year(year)
                    .principal(toMoney(principal))
                    .conservative(toMoney(conservative))
                    .base(toMoney(base))
                    .optimistic(toMoney(optimistic))
                    .realConservative(toMoney(conservative / discountFactor))
                    .realBase(toMoney(base / discountFactor))
                    .realOptimistic(toMoney(optimistic / discountFactor))
                    .build());
        }

        return ProjectionResponse.builder()
                .years(years)
                .inflationRate(BigDecimal.valueOf(inflationPct).setScale(2, RoundingMode.HALF_UP))
                .extraMonthlyContribution(toMoney(extraMonthly))
                .points(points)
                .finalBreakdownByType(finalBreakdown)
                .build();
    }

    private static ReturnBand resolveBand(PersonalAsset asset, Map<AssetType, BigDecimal> customReturns) {
        AssetType type = asset.getAssetType();
        ReturnBand fallback = DEFAULT_BANDS.getOrDefault(type, new ReturnBand(2.0, 5.0, 8.0));

        if (customReturns != null && customReturns.containsKey(type) && customReturns.get(type) != null) {
            double r = customReturns.get(type).doubleValue();
            return buildBandAround(type, r);
        }

        if (type == AssetType.SAVINGS || type == AssetType.BOND) {
            if (asset.getAnnualInterestRate() != null) {
                double r = asset.getAnnualInterestRate().doubleValue();
                return new ReturnBand(Math.max(0.0, r - 0.5), r, r + 0.5);
            }
            return fallback;
        }

        if (asset.getExpectedReturnRate() != null) {
            return buildBandAround(type, asset.getExpectedReturnRate().doubleValue());
        }

        return fallback;
    }

    private static ReturnBand buildBandAround(AssetType type, double baseRate) {
        if (type == AssetType.CASH) {
            return new ReturnBand(Math.max(0.0, baseRate), baseRate, baseRate);
        }
        double spread = (type == AssetType.SAVINGS || type == AssetType.BOND) ? 0.5 : 3.0;
        return new ReturnBand(baseRate - spread, baseRate, baseRate + spread);
    }

    /**
     * Công thức lãi kép hàng tháng chuẩn xác:
     * FV = P*(1 + r/12)^n + PMT * [((1 + r/12)^n - 1) / (r/12)]
     */
    public static double futureValue(double principal, double monthlyPmt, double annualRatePercent, int years) {
        if (years <= 0) {
            return principal;
        }
        int months = years * 12;
        double monthlyRate = annualRatePercent / 100.0 / 12.0;
        if (Math.abs(monthlyRate) < 1e-12) {
            return principal + monthlyPmt * months;
        }
        double growth = Math.pow(1.0 + monthlyRate, months);
        double fvPrincipal = principal * growth;
        double fvContributions = monthlyPmt * ((growth - 1.0) / monthlyRate);
        return Math.max(0.0, fvPrincipal + fvContributions);
    }

    private static BigDecimal toMoney(double value) {
        if (!Double.isFinite(value) || value < 0.0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP);
    }
}
