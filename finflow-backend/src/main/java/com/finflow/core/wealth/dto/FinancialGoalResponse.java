package com.finflow.core.wealth.dto;

import com.finflow.core.wealth.enums.GoalStatus;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Data
@Builder
public class FinancialGoalResponse {
    private UUID id;
    private String name;
    private BigDecimal targetAmount;
    private BigDecimal currentSavedAmount;
    private BigDecimal effectiveSavedAmount;
    private BigDecimal remainingAmount;
    private BigDecimal progressPercent;
    private BigDecimal monthlyContribution;
    private LocalDate targetDate;
    private Integer estimatedMonthsToGoal;
    private BigDecimal requiredMonthly;
    private boolean behindSchedule;
    private List<UUID> linkedAssetIds;
    private GoalStatus status;
}
