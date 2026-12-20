package com.finflow.core.wealth.util;

import com.finflow.core.wealth.domain.PersonalAsset;
import com.finflow.core.wealth.dto.ProjectionRequest;
import com.finflow.core.wealth.dto.ProjectionResponse;
import com.finflow.core.wealth.enums.AssetType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class WealthProjectionCalculatorTest {

    @Test
    @DisplayName("futureValue matches exact monthly compounding formula within 1 VND")
    void futureValue_monthlyCompounding_isAccurate() {
        // P = 100,000,000, PMT = 2,000,000/month, r = 6%/year (0.5%/month), t = 5 years (60 months)
        double fv = WealthProjectionCalculator.futureValue(100_000_000, 2_000_000, 6.0, 5);
        double expected = 100_000_000 * Math.pow(1.005, 60) + 2_000_000 * ((Math.pow(1.005, 60) - 1) / 0.005);

        assertThat(fv).isCloseTo(expected, within(1.0));
    }

    @Test
    @DisplayName("futureValue with 0% interest equals principal plus monthly contributions")
    void futureValue_zeroInterest_equalsLinearSum() {
        double fv = WealthProjectionCalculator.futureValue(10_000_000, 1_000_000, 0.0, 3);
        assertThat(fv).isCloseTo(46_000_000.0, within(0.01));
    }

    @Test
    @DisplayName("calculate with years=0 returns initial value point only")
    void calculate_zeroYears_returnsSingleInitialPoint() {
        PersonalAsset savings = PersonalAsset.builder()
                .assetType(AssetType.SAVINGS)
                .currentValue(new BigDecimal("50000000"))
                .annualInterestRate(new BigDecimal("6.0"))
                .build();

        ProjectionResponse response = WealthProjectionCalculator.calculate(
                List.of(savings),
                ProjectionRequest.builder().years(0).inflationRate(new BigDecimal("4.0")).build());

        assertThat(response.getPoints()).hasSize(1);
        assertThat(response.getPoints().get(0).getBase()).isEqualByComparingTo("50000000");
        assertThat(response.getPoints().get(0).getRealBase()).isEqualByComparingTo("50000000");
    }

    @Test
    @DisplayName("calculate guarantees conservative <= base <= optimistic and discounts real purchasing power by inflation")
    void calculate_scenariosAndInflation_areConsistent() {
        PersonalAsset stock = PersonalAsset.builder()
                .assetType(AssetType.STOCK)
                .currentValue(new BigDecimal("100000000"))
                .monthlyContribution(new BigDecimal("1000000"))
                .build();

        ProjectionResponse response = WealthProjectionCalculator.calculate(
                List.of(stock),
                ProjectionRequest.builder()
                        .years(10)
                        .extraMonthlyContribution(BigDecimal.ZERO)
                        .inflationRate(new BigDecimal("4.0"))
                        .build());

        assertThat(response.getPoints()).hasSize(11);
        ProjectionResponse.ProjectionPoint year10 = response.getPoints().get(10);

        assertThat(year10.getConservative()).isLessThanOrEqualTo(year10.getBase());
        assertThat(year10.getBase()).isLessThanOrEqualTo(year10.getOptimistic());

        double expectedRealBase = year10.getBase().doubleValue() / Math.pow(1.04, 10);
        assertThat(year10.getRealBase().doubleValue()).isCloseTo(expectedRealBase, within(1.0));
        assertThat(year10.getRealBase()).isLessThan(year10.getBase());
    }

    @Test
    @DisplayName("calculate supports empty portfolio when extraMonthlyContribution > 0")
    void calculate_emptyPortfolioWithContribution_projectsGrowth() {
        ProjectionResponse response = WealthProjectionCalculator.calculate(
                List.of(),
                ProjectionRequest.builder()
                        .years(5)
                        .extraMonthlyContribution(new BigDecimal("5000000"))
                        .inflationRate(new BigDecimal("4.0"))
                        .build());

        ProjectionResponse.ProjectionPoint year5 = response.getPoints().get(5);
        assertThat(year5.getPrincipal()).isEqualByComparingTo("300000000");
        assertThat(year5.getBase()).isGreaterThan(year5.getPrincipal());
    }

    @Test
    @DisplayName("calculate honors customReturns overrides per AssetType")
    void calculate_customReturns_overridesDefaults() {
        PersonalAsset gold = PersonalAsset.builder()
                .assetType(AssetType.GOLD)
                .currentValue(new BigDecimal("100000000"))
                .build();

        ProjectionResponse defaultProj = WealthProjectionCalculator.calculate(
                List.of(gold), ProjectionRequest.builder().years(5).build());
        ProjectionResponse highProj = WealthProjectionCalculator.calculate(
                List.of(gold), ProjectionRequest.builder()
                        .years(5)
                        .customReturns(Map.of(AssetType.GOLD, new BigDecimal("12.0")))
                        .build());

        assertThat(highProj.getPoints().get(5).getBase()).isGreaterThan(defaultProj.getPoints().get(5).getBase());
    }
}
