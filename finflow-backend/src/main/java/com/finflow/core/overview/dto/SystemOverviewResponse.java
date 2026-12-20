package com.finflow.core.overview.dto;

import com.finflow.core.wealth.dto.WealthOverviewResponse;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Data
@Builder
public class SystemOverviewResponse {
    private boolean hasWealthPin;
    private NetWorthSummary netWorthSummary;
    private SavingsPulse savingsPulse;
    private FamilySummary familySummary;
    private List<ActionItem> actionItems;
    private List<ActivityItem> recentActivities;

    /** Các trường mở rộng sẵn cho Giai đoạn 3–5 (trả null an toàn ở Giai đoạn 2). */
    private Object mascotSummary;
    private Object emergencyFund;
    private Object topGoal;
    private Integer latestHealthScore;

    @Data
    @Builder
    public static class NetWorthSummary {
        private BigDecimal totalAssets;
        private BigDecimal totalLiabilities;
        private BigDecimal netWorth;
        private BigDecimal totalCostBasis;
        private BigDecimal profitLoss;
        private BigDecimal profitLossPercent;
        private int assetCount;
        private List<WealthOverviewResponse.AllocationSlice> topCategories;
    }

    @Data
    @Builder
    public static class SavingsPulse {
        private BigDecimal monthlyAssetDeposited;
        private BigDecimal monthlyPersonalExpense;
    }

    @Data
    @Builder
    public static class FamilySummary {
        private UUID familyId;
        private String familyName;
        private String role;
        private int memberCount;
        private BigDecimal monthlyTotalExpense;
        private BigDecimal monthlyBudget;
        private BigDecimal budgetUsedPercent;
        private int billingDate;
        private int daysUntilBilling;
        private int pendingBillsCount;
        private int waitingConfirmBillsCount;
    }

    @Data
    @Builder
    public static class ActionItem {
        private String id;
        private String severity; // HIGH, MEDIUM, INFO
        private String source;   // FAMILY, WEALTH
        private String title;
        private String description;
        private String actionLabel;
        private String actionUrl;
    }

    @Data
    @Builder
    public static class ActivityItem {
        private String id;
        private String source; // FAMILY, WEALTH
        private String title;
        private String subtitle;
        private BigDecimal amount;
        private boolean positive;
        private LocalDate date;
    }
}
