package com.finflow.core.overview.service;

import com.finflow.core.enums.RoleEnum;
import com.finflow.core.enums.SettlementBillStatusEnum;
import com.finflow.core.expense.domain.Expense;
import com.finflow.core.expense.repository.ExpenseRepository;
import com.finflow.core.family.domain.Family;
import com.finflow.core.family.domain.User;
import com.finflow.core.overview.dto.SystemOverviewResponse;
import com.finflow.core.settlement.domain.Settlement;
import com.finflow.core.settlement.domain.SettlementBill;
import com.finflow.core.settlement.repository.SettlementBillRepository;
import com.finflow.core.settlement.repository.SettlementRepository;
import com.finflow.core.wealth.domain.AiAdviceRecord;
import com.finflow.core.wealth.domain.AssetTransaction;
import com.finflow.core.wealth.domain.PersonalAsset;
import com.finflow.core.wealth.domain.PersonalLiability;
import com.finflow.core.wealth.dto.AssetResponse;
import com.finflow.core.wealth.dto.FinancialGoalResponse;
import com.finflow.core.wealth.dto.RiskProfileResponse;
import com.finflow.core.wealth.dto.WealthOverviewResponse;
import com.finflow.core.wealth.enums.AssetTransactionType;
import com.finflow.core.wealth.enums.GoalStatus;
import com.finflow.core.wealth.repository.AiAdviceRecordRepository;
import com.finflow.core.wealth.repository.AssetTransactionRepository;
import com.finflow.core.wealth.repository.PersonalAssetRepository;
import com.finflow.core.wealth.repository.PersonalLiabilityRepository;
import com.finflow.core.wealth.service.WealthAssetService;
import com.finflow.core.wealth.service.WealthGoalService;
import com.finflow.core.wealth.service.WealthPinService;
import com.finflow.core.wealth.service.WealthRiskProfileService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class SystemOverviewService {
    static final ZoneId VIETNAM_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final BigDecimal BUDGET_WARN_THRESHOLD = BigDecimal.valueOf(80);
    private static final int MAX_ACTION_ITEMS = 5;
    private static final int MAX_RECENT_ACTIVITIES = 6;

    private final WealthAssetService wealthAssetService;
    private final WealthPinService wealthPinService;
    private final WealthRiskProfileService wealthRiskProfileService;
    private final WealthGoalService wealthGoalService;
    private final PersonalAssetRepository personalAssetRepository;
    private final PersonalLiabilityRepository personalLiabilityRepository;
    private final AiAdviceRecordRepository aiAdviceRecordRepository;
    private final AssetTransactionRepository assetTransactionRepository;
    private final ExpenseRepository expenseRepository;
    private final SettlementBillRepository settlementBillRepository;
    private final SettlementRepository settlementRepository;

    LocalDate today() {
        return LocalDate.now(VIETNAM_ZONE);
    }

    @Transactional(readOnly = true)
    public SystemOverviewResponse getSummary(User user) {
        LocalDate today = today();
        LocalDate monthStart = today.withDayOfMonth(1);
        LocalDate monthEnd = YearMonth.from(today).atEndOfMonth();

        WealthOverviewResponse wealth = wealthAssetService.getOverview(user);
        boolean hasPin = wealthPinService.getStatus(user).isHasPin();

        List<WealthOverviewResponse.AllocationSlice> topCategories = wealth.getByType() == null
                ? List.of()
                : wealth.getByType().stream().limit(3).toList();

        SystemOverviewResponse.NetWorthSummary netWorthSummary = SystemOverviewResponse.NetWorthSummary.builder()
                .totalAssets(wealth.getTotalAssets())
                .totalLiabilities(wealth.getTotalLiabilities())
                .netWorth(wealth.getNetWorth())
                .totalCostBasis(wealth.getTotalCostBasis())
                .profitLoss(wealth.getProfitLoss())
                .profitLossPercent(wealth.getProfitLossPercent())
                .assetCount(wealth.getAssetCount())
                .topCategories(topCategories)
                .build();

        BigDecimal monthlyDeposited = assetTransactionRepository
                .findByUserIdAndTransactionDateBetween(user.getId(), monthStart, monthEnd)
                .stream()
                .filter(tx -> tx.getType() == AssetTransactionType.DEPOSIT || tx.getType() == AssetTransactionType.INITIAL)
                .map(AssetTransaction::getAmountDelta)
                .filter(delta -> delta != null && delta.signum() > 0)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        List<SystemOverviewResponse.ActionItem> actionItems = new ArrayList<>();
        List<ActivityCandidate> candidates = new ArrayList<>();

        SystemOverviewResponse.FamilySummary familySummary = null;
        BigDecimal monthlyPersonalExpense = BigDecimal.ZERO.setScale(2);

        Family family = user.getFamily();
        if (family != null) {
            List<Expense> monthExpenses = expenseRepository.findByFamilyIdAndDateBetween(
                    family.getId(), monthStart, monthEnd);

            BigDecimal monthlyTotal = monthExpenses.stream()
                    .map(Expense::getAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add)
                    .setScale(2, RoundingMode.HALF_UP);

            String userIdStr = user.getId().toString();
            monthlyPersonalExpense = monthExpenses.stream()
                    .filter(e -> userIdStr.equals(e.getPaidByUserId()))
                    .map(Expense::getAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add)
                    .setScale(2, RoundingMode.HALF_UP);

            BigDecimal budget = family.getMonthlyBudget();
            BigDecimal budgetUsedPercent = (budget != null && budget.signum() > 0)
                    ? monthlyTotal.multiply(HUNDRED).divide(budget, 1, RoundingMode.HALF_UP)
                    : null;

            List<SettlementBill> myBills = settlementBillRepository.findByUserId(user.getId());
            int pendingBillsCount = (int) myBills.stream()
                    .filter(b -> b.getStatus() == SettlementBillStatusEnum.PENDING
                            && b.getAmount() != null && b.getAmount().signum() > 0)
                    .count();

            int waitingConfirmBillsCount = 0;
            if (user.getRole() == RoleEnum.HEAD) {
                List<Settlement> settlements = settlementRepository.findByFamilyId(family.getId());
                waitingConfirmBillsCount = (int) settlements.stream()
                        .filter(s -> s.getSettlementBills() != null)
                        .flatMap(s -> s.getSettlementBills().stream())
                        .filter(b -> b.getStatus() == SettlementBillStatusEnum.WAITING_FOR_CONFIRMATION)
                        .count();
            }

            int billingDate = family.getBillingDate() != null ? family.getBillingDate() : 1;
            int daysUntilBilling = computeDaysUntilBilling(today, billingDate);
            int memberCount = family.getMembers() != null ? family.getMembers().size() : 1;

            familySummary = SystemOverviewResponse.FamilySummary.builder()
                    .familyId(family.getId())
                    .familyName(family.getName())
                    .role(user.getRole().name())
                    .memberCount(memberCount)
                    .monthlyTotalExpense(monthlyTotal)
                    .monthlyBudget(budget)
                    .budgetUsedPercent(budgetUsedPercent)
                    .billingDate(billingDate)
                    .daysUntilBilling(daysUntilBilling)
                    .pendingBillsCount(pendingBillsCount)
                    .waitingConfirmBillsCount(waitingConfirmBillsCount)
                    .build();

            // Action items from Family workspace
            if (pendingBillsCount > 0) {
                actionItems.add(SystemOverviewResponse.ActionItem.builder()
                        .id("family-pending-bills")
                        .severity("HIGH")
                        .source("FAMILY")
                        .title("Có " + pendingBillsCount + " hóa đơn chốt sổ chờ thanh toán")
                        .description("Quét mã VietQR hoặc nộp minh chứng chuyển khoản để hoàn tất kỳ chốt sổ.")
                        .actionLabel("Đi thanh toán")
                        .actionUrl("/settlement")
                        .build());
            }
            if (waitingConfirmBillsCount > 0) {
                actionItems.add(SystemOverviewResponse.ActionItem.builder()
                        .id("family-waiting-confirm")
                        .severity("HIGH")
                        .source("FAMILY")
                        .title("Có " + waitingConfirmBillsCount + " minh chứng đang chờ Chủ hộ duyệt")
                        .description("Thành viên đã gửi biên lai chuyển khoản, kiểm tra và xác nhận giúp cả nhà nha.")
                        .actionLabel("Duyệt ngay")
                        .actionUrl("/settlement")
                        .build());
            }
            if (budgetUsedPercent != null && budgetUsedPercent.compareTo(BUDGET_WARN_THRESHOLD) >= 0) {
                boolean exceeded = budgetUsedPercent.compareTo(HUNDRED) >= 0;
                actionItems.add(SystemOverviewResponse.ActionItem.builder()
                        .id("family-budget-alert")
                        .severity(exceeded ? "HIGH" : "MEDIUM")
                        .source("FAMILY")
                        .title(exceeded
                                ? "Chi tiêu gia đình đã vượt ngân sách tháng (" + budgetUsedPercent.stripTrailingZeros().toPlainString() + "%)"
                                : "Chi tiêu gia đình đã chạm " + budgetUsedPercent.stripTrailingZeros().toPlainString() + "% ngân sách tháng")
                        .description("Rà soát lại các khoản chi tháng " + today.getMonthValue() + " để cân đối hợp lý.")
                        .actionLabel("Xem chi tiêu")
                        .actionUrl("/expenses")
                        .build());
            }

            // Recent expenses for unified activity feed
            monthExpenses.stream()
                    .sorted(Comparator.comparing(Expense::getExpenseDate, Comparator.nullsLast(Comparator.reverseOrder()))
                            .thenComparing(Expense::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                    .limit(MAX_RECENT_ACTIVITIES)
                    .forEach(exp -> candidates.add(new ActivityCandidate(
                            exp.getExpenseDate() != null ? exp.getExpenseDate() : today,
                            exp.getCreatedAt() != null ? exp.getCreatedAt().toInstant().toEpochMilli() : 0L,
                            SystemOverviewResponse.ActivityItem.builder()
                                    .id("exp-" + exp.getId())
                                    .source("FAMILY")
                                    .title(exp.getTitle())
                                    .subtitle("Chi tiêu · " + family.getName())
                                    .amount(exp.getAmount())
                                    .positive(false)
                                    .date(exp.getExpenseDate())
                                    .build()
                    )));
        }

        // Action items from Wealth workspace (upcoming maturities & allocation drift)
        RiskProfileResponse riskProfile = wealthRiskProfileService.getProfile(user);
        Map<String, Object> mascotSummary = null;
        if (riskProfile != null && riskProfile.isConfigured()) {
            mascotSummary = new HashMap<>();
            mascotSummary.put("mascotType", riskProfile.getMascotType().name());
            mascotSummary.put("mascotName", riskProfile.getMascotName());
            mascotSummary.put("profileLabel", riskProfile.getProfileLabel());
            mascotSummary.put("riskScore", riskProfile.getRiskScore());
            mascotSummary.put("rebalanceNeeded", riskProfile.isRebalanceNeeded());

            if (riskProfile.isRebalanceNeeded()) {
                actionItems.add(SystemOverviewResponse.ActionItem.builder()
                        .id("wealth-rebalance-drift")
                        .severity("MEDIUM")
                        .source("WEALTH")
                        .title("Danh mục tài sản đang lệch trên 10% so với khẩu vị " + riskProfile.getMascotName())
                        .description("Xem gợi ý phân bổ dòng tiền mới để cân bằng lại danh mục mà không cần bán tháo.")
                        .actionLabel("Tái cân bằng")
                        .actionUrl("/wealth/risk-profile")
                        .build());
            }
        }

        List<AssetResponse> maturities = wealth.getUpcomingMaturities() != null ? wealth.getUpcomingMaturities() : List.of();
        for (AssetResponse asset : maturities) {
            long days = asset.getDaysToMaturity() != null ? asset.getDaysToMaturity() : 0;
            String title = days < 0
                    ? asset.getName() + " đã quá hạn đáo hạn " + Math.abs(days) + " ngày"
                    : days == 0
                    ? asset.getName() + " đáo hạn hôm nay"
                    : asset.getName() + " sắp đáo hạn sau " + days + " ngày";
            actionItems.add(SystemOverviewResponse.ActionItem.builder()
                    .id("wealth-maturity-" + asset.getId())
                    .severity(days <= 0 ? "HIGH" : "MEDIUM")
                    .source("WEALTH")
                    .title(title)
                    .description("Kiểm tra lãi suất tái tục hoặc cập nhật kỳ hạn mới cho tài sản này.")
                    .actionLabel("Xem danh mục")
                    .actionUrl("/wealth/assets")
                    .build());
        }

        // Upcoming liability due dates (within 3 days) & latest AI score
        List<PersonalLiability> liabilities = personalLiabilityRepository != null
                ? personalLiabilityRepository.findByUserIdOrderByRemainingBalanceDesc(user.getId())
                : List.of();
        for (PersonalLiability l : liabilities) {
            if (l.getRemainingBalance() != null && l.getRemainingBalance().signum() > 0 && l.getDueDayOfMonth() != null) {
                int daysToDue = computeDaysUntilBilling(today, l.getDueDayOfMonth());
                if (daysToDue <= 3) {
                    actionItems.add(SystemOverviewResponse.ActionItem.builder()
                            .id("wealth-liability-" + l.getId())
                            .severity(daysToDue == 0 ? "HIGH" : "MEDIUM")
                            .source("WEALTH")
                            .title(daysToDue == 0
                                    ? "Khoản nợ " + l.getName() + " đến hạn trả hôm nay"
                                    : "Khoản nợ " + l.getName() + " đến hạn sau " + daysToDue + " ngày")
                            .description("Nhớ thanh toán đúng hạn để tránh phí phạt hoặc lãi quá hạn nha.")
                            .actionLabel("Xem khoản nợ")
                            .actionUrl("/wealth/assets")
                            .build());
                }
            }
        }

        // Sort action items: HIGH -> MEDIUM -> INFO, cap at 5
        actionItems.sort(Comparator.comparingInt(item -> severityRank(item.getSeverity())));
        List<SystemOverviewResponse.ActionItem> topActions = actionItems.size() > MAX_ACTION_ITEMS
                ? new ArrayList<>(actionItems.subList(0, MAX_ACTION_ITEMS))
                : actionItems;

        // Recent wealth transactions for unified activity feed
        Map<UUID, String> assetNameById = new HashMap<>();
        for (PersonalAsset asset : personalAssetRepository.findByUserId(user.getId())) {
            assetNameById.put(asset.getId(), asset.getName());
        }

        List<AssetTransaction> recentTx = assetTransactionRepository
                .findTop10ByUserIdOrderByTransactionDateDescCreatedAtDesc(user.getId());
        for (AssetTransaction tx : recentTx) {
            String assetName = assetNameById.getOrDefault(tx.getAssetId(), "Tài sản cá nhân");
            candidates.add(new ActivityCandidate(
                    tx.getTransactionDate() != null ? tx.getTransactionDate() : today,
                    tx.getCreatedAt() != null ? tx.getCreatedAt().toInstant().toEpochMilli() : 0L,
                    SystemOverviewResponse.ActivityItem.builder()
                            .id("tx-" + tx.getId())
                            .source("WEALTH")
                            .title(transactionLabel(tx.getType()) + " · " + assetName)
                            .subtitle(tx.getNote() != null ? tx.getNote() : "Biến động tài sản cá nhân")
                            .amount(tx.getAmountDelta() != null ? tx.getAmountDelta().abs() : BigDecimal.ZERO)
                            .positive(tx.getAmountDelta() != null && tx.getAmountDelta().signum() >= 0)
                            .date(tx.getTransactionDate())
                            .build()
            ));
        }

        List<SystemOverviewResponse.ActivityItem> recentActivities = candidates.stream()
                .sorted(Comparator.comparing(ActivityCandidate::date).reversed()
                        .thenComparing(Comparator.comparingLong(ActivityCandidate::epochMs).reversed()))
                .limit(MAX_RECENT_ACTIVITIES)
                .map(ActivityCandidate::item)
                .toList();

        // Emergency Fund Runway & Top Goal
        BigDecimal liquidAssets = wealth.getLiquidAssets() != null ? wealth.getLiquidAssets() : BigDecimal.ZERO;
        BigDecimal baselineExpense = (riskProfile != null && riskProfile.getMonthlyExpenseBaseline() != null
                && riskProfile.getMonthlyExpenseBaseline().signum() > 0)
                ? riskProfile.getMonthlyExpenseBaseline()
                : null;
        String expenseSource = null;
        if (baselineExpense != null) {
            expenseSource = "MANUAL";
        } else if (familySummary != null && familySummary.getMonthlyTotalExpense() != null
                && familySummary.getMonthlyTotalExpense().signum() > 0) {
            int members = Math.max(1, familySummary.getMemberCount());
            baselineExpense = familySummary.getMonthlyTotalExpense()
                    .divide(BigDecimal.valueOf(members), 2, RoundingMode.HALF_UP);
            expenseSource = "FAMILY_AVG";
        }

        Map<String, Object> emergencyFund = new HashMap<>();
        emergencyFund.put("liquidAssets", liquidAssets);
        emergencyFund.put("monthlyExpense", baselineExpense);
        emergencyFund.put("expenseSource", expenseSource);
        if (baselineExpense != null && baselineExpense.signum() > 0) {
            BigDecimal runway = liquidAssets.divide(baselineExpense, 1, RoundingMode.HALF_UP);
            emergencyFund.put("runwayMonths", runway);
            String efStatus = runway.compareTo(BigDecimal.valueOf(6)) >= 0
                    ? "SOLID"
                    : runway.compareTo(BigDecimal.valueOf(3)) >= 0 ? "MODERATE" : "LOW";
            emergencyFund.put("status", efStatus);
        } else {
            emergencyFund.put("runwayMonths", null);
            emergencyFund.put("status", "UNCONFIGURED");
        }

        List<FinancialGoalResponse> goals = wealthGoalService.listGoals(user);
        FinancialGoalResponse topGoal = goals == null ? null : goals.stream()
                .filter(g -> g.getStatus() == GoalStatus.IN_PROGRESS)
                .findFirst()
                .orElse(goals.isEmpty() ? null : goals.get(0));

        Integer latestHealthScore = null;
        if (aiAdviceRecordRepository != null) {
            List<AiAdviceRecord> records = aiAdviceRecordRepository.findTop10ByUserIdOrderByCreatedAtDesc(user.getId());
            if (records != null && !records.isEmpty()) {
                latestHealthScore = records.get(0).getHealthScore();
            }
        }

        return SystemOverviewResponse.builder()
                .hasWealthPin(hasPin)
                .netWorthSummary(netWorthSummary)
                .savingsPulse(SystemOverviewResponse.SavingsPulse.builder()
                        .monthlyAssetDeposited(monthlyDeposited)
                        .monthlyPersonalExpense(monthlyPersonalExpense)
                        .build())
                .familySummary(familySummary)
                .actionItems(topActions)
                .recentActivities(recentActivities)
                .mascotSummary(mascotSummary)
                .emergencyFund(emergencyFund)
                .topGoal(topGoal)
                .latestHealthScore(latestHealthScore)
                .build();
    }

    static int computeDaysUntilBilling(LocalDate today, int billingDate) {
        int clampedDay = Math.min(Math.max(billingDate, 1), YearMonth.from(today).lengthOfMonth());
        LocalDate nextBilling = today.withDayOfMonth(clampedDay);
        if (nextBilling.isBefore(today)) {
            YearMonth nextMonth = YearMonth.from(today).plusMonths(1);
            nextBilling = nextMonth.atDay(Math.min(Math.max(billingDate, 1), nextMonth.lengthOfMonth()));
        }
        return (int) ChronoUnit.DAYS.between(today, nextBilling);
    }

    private static int severityRank(String severity) {
        return switch (severity) {
            case "HIGH" -> 0;
            case "MEDIUM" -> 1;
            default -> 2;
        };
    }

    private static String transactionLabel(AssetTransactionType type) {
        return switch (type) {
            case INITIAL -> "Khởi tạo";
            case DEPOSIT -> "Nạp thêm";
            case WITHDRAW -> "Rút bớt";
            case REVALUE -> "Cập nhật giá";
            case INTEREST -> "Nhận lãi";
        };
    }

    private record ActivityCandidate(LocalDate date, long epochMs, SystemOverviewResponse.ActivityItem item) {}
}
