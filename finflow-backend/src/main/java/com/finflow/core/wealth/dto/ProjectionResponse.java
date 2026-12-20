package com.finflow.core.wealth.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Data
@Builder
public class ProjectionResponse {
    private int years;
    private BigDecimal inflationRate;
    private BigDecimal extraMonthlyContribution;
    private List<ProjectionPoint> points;
    private Map<String, BigDecimal> finalBreakdownByType;

    @Data
    @Builder
    public static class ProjectionPoint {
        private int year;
        private BigDecimal principal;
        private BigDecimal conservative;
        private BigDecimal base;
        private BigDecimal optimistic;
        private BigDecimal realConservative;
        private BigDecimal realBase;
        private BigDecimal realOptimistic;
    }
}
