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
import com.finflow.core.wealth.domain.AssetTransaction;
import com.finflow.core.wealth.domain.PersonalAsset;
import com.finflow.core.wealth.dto.AssetResponse;
import com.finflow.core.wealth.dto.PinStatusResponse;
import com.finflow.core.wealth.dto.WealthOverviewResponse;
import com.finflow.core.wealth.enums.AssetTransactionType;
import com.finflow.core.wealth.enums.AssetType;
import com.finflow.core.wealth.repository.AiAdviceRecordRepository;
import com.finflow.core.wealth.repository.AssetTransactionRepository;
import com.finflow.core.wealth.repository.PersonalAssetRepository;
import com.finflow.core.wealth.repository.PersonalLiabilityRepository;
import com.finflow.core.wealth.service.WealthAssetService;
import com.finflow.core.wealth.service.WealthGoalService;
import com.finflow.core.wealth.service.WealthPinService;
import com.finflow.core.wealth.service.WealthRiskProfileService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SystemOverviewServiceTest {
    private static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh");

    @Mock
    private WealthAssetService wealthAssetService;
    @Mock
    private WealthPinService wealthPinService;
    @Mock
    private WealthRiskProfileService wealthRiskProfileService;
    @Mock
    private WealthGoalService wealthGoalService;
    @Mock
    private PersonalAssetRepository personalAssetRepository;
    @Mock
    private PersonalLiabilityRepository personalLiabilityRepository;
    @Mock
    private AiAdviceRecordRepository aiAdviceRecordRepository;
    @Mock
    private AssetTransactionRepository assetTransactionRepository;
    @Mock
    private ExpenseRepository expenseRepository;
    @Mock
    private SettlementBillRepository settlementBillRepository;
    @Mock
    private SettlementRepository settlementRepository;

    @InjectMocks
    private SystemOverviewService service;

    private User headUser;
    private Family family;

    @BeforeEach
    void setUp() {
        family = Family.builder()
                .id(UUID.randomUUID())
                .name("Gia đình Hạnh Phúc")
                .billingDate(25)
                .monthlyBudget(new BigDecimal("10000000"))
                .build();
        headUser = User.builder()
                .id(UUID.randomUUID())
                .email("head@gmail.com")
                .fullName("Chủ Hộ")
                .role(RoleEnum.HEAD)
                .family(family)
                .build();
        family.setMembers(List.of(headUser));
    }

    private WealthOverviewResponse sampleWealth(List<AssetResponse> maturities) {
        return WealthOverviewResponse.builder()
                .totalAssets(new BigDecimal("50000000"))
                .totalCostBasis(new BigDecimal("45000000"))
                .profitLoss(new BigDecimal("5000000"))
                .profitLossPercent(new BigDecimal("11.11"))
                .totalLiabilities(BigDecimal.ZERO)
                .netWorth(new BigDecimal("50000000"))
                .assetCount(2)
                .byType(List.of(WealthOverviewResponse.AllocationSlice.builder()
                        .key("SAVINGS").value(new BigDecimal("50000000")).percent(new BigDecimal("100")).count(2).build()))
                .byGroup(List.of())
                .history(List.of())
                .topAssets(List.of())
                .upcomingMaturities(maturities)
                .build();
    }

    @Test
    @DisplayName("getSummary builds prioritized action items for family bills, budget alert, and maturing assets")
    void getSummary_withFamilyAndAlerts_prioritizesActions() {
        LocalDate today = LocalDate.now(VN);
        AssetResponse maturing = AssetResponse.builder()
                .id(UUID.randomUUID())
                .name("Sổ MB 12T")
                .assetType(AssetType.SAVINGS)
                .daysToMaturity(3L)
                .build();

        when(wealthAssetService.getOverview(headUser)).thenReturn(sampleWealth(List.of(maturing)));
        when(wealthPinService.getStatus(headUser)).thenReturn(PinStatusResponse.builder().hasPin(true).build());
        when(assetTransactionRepository.findByUserIdAndTransactionDateBetween(eq(headUser.getId()), any(), any()))
                .thenReturn(List.of(
                        AssetTransaction.builder().type(AssetTransactionType.DEPOSIT).amountDelta(new BigDecimal("3000000")).build(),
                        AssetTransaction.builder().type(AssetTransactionType.REVALUE).amountDelta(new BigDecimal("1000000")).build()
                ));
        when(expenseRepository.findByFamilyIdAndDateBetween(eq(family.getId()), any(), any()))
                .thenReturn(List.of(Expense.builder()
                        .id(UUID.randomUUID())
                        .title("Tiền siêu thị")
                        .amount(new BigDecimal("9000000"))
                        .paidByUserId(headUser.getId().toString())
                        .expenseDate(today)
                        .build()));
        when(settlementBillRepository.findByUserId(headUser.getId()))
                .thenReturn(List.of(SettlementBill.builder()
                        .status(SettlementBillStatusEnum.PENDING)
                        .amount(new BigDecimal("500000"))
                        .build()));
        when(settlementRepository.findByFamilyId(family.getId()))
                .thenReturn(List.of(Settlement.builder()
                        .settlementBills(List.of(SettlementBill.builder()
                                .status(SettlementBillStatusEnum.WAITING_FOR_CONFIRMATION)
                                .build()))
                        .build()));
        when(personalAssetRepository.findByUserId(headUser.getId())).thenReturn(List.of());
        when(assetTransactionRepository.findTop10ByUserIdOrderByTransactionDateDescCreatedAtDesc(headUser.getId()))
                .thenReturn(List.of());

        SystemOverviewResponse summary = service.getSummary(headUser);

        assertThat(summary.isHasWealthPin()).isTrue();
        assertThat(summary.getNetWorthSummary().getNetWorth()).isEqualByComparingTo("50000000");
        assertThat(summary.getSavingsPulse().getMonthlyAssetDeposited()).isEqualByComparingTo("3000000");
        assertThat(summary.getFamilySummary().getBudgetUsedPercent()).isEqualByComparingTo("90.0");
        assertThat(summary.getFamilySummary().getPendingBillsCount()).isEqualTo(1);
        assertThat(summary.getFamilySummary().getWaitingConfirmBillsCount()).isEqualTo(1);

        assertThat(summary.getActionItems()).hasSize(4);
        assertThat(summary.getActionItems().get(0).getSeverity()).isEqualTo("HIGH");
        assertThat(summary.getActionItems()).extracting(SystemOverviewResponse.ActionItem::getId)
                .contains("family-pending-bills", "family-waiting-confirm", "family-budget-alert");
    }

    @Test
    @DisplayName("getSummary works cleanly without NPE when user has no family")
    void getSummary_withoutFamily_returnsNullFamilySummary() {
        User soloUser = User.builder().id(UUID.randomUUID()).email("solo@gmail.com").role(RoleEnum.USER).family(null).build();

        when(wealthAssetService.getOverview(soloUser)).thenReturn(sampleWealth(List.of()));
        when(wealthPinService.getStatus(soloUser)).thenReturn(PinStatusResponse.builder().hasPin(false).build());
        when(assetTransactionRepository.findByUserIdAndTransactionDateBetween(eq(soloUser.getId()), any(), any()))
                .thenReturn(List.of());
        when(personalAssetRepository.findByUserId(soloUser.getId())).thenReturn(List.of());
        when(assetTransactionRepository.findTop10ByUserIdOrderByTransactionDateDescCreatedAtDesc(soloUser.getId()))
                .thenReturn(List.of());

        SystemOverviewResponse summary = service.getSummary(soloUser);

        assertThat(summary.getFamilySummary()).isNull();
        assertThat(summary.getNetWorthSummary().getNetWorth()).isEqualByComparingTo("50000000");
        assertThat(summary.getActionItems()).isEmpty();
    }

    @Test
    @DisplayName("getSummary merges and sorts recent activities across family expenses and wealth transactions")
    void getSummary_mergesRecentActivitiesChronologically() {
        LocalDate today = LocalDate.now(VN);
        UUID assetId = UUID.randomUUID();

        when(wealthAssetService.getOverview(headUser)).thenReturn(sampleWealth(List.of()));
        when(wealthPinService.getStatus(headUser)).thenReturn(PinStatusResponse.builder().hasPin(false).build());
        when(assetTransactionRepository.findByUserIdAndTransactionDateBetween(eq(headUser.getId()), any(), any()))
                .thenReturn(List.of());
        when(expenseRepository.findByFamilyIdAndDateBetween(eq(family.getId()), any(), any()))
                .thenReturn(List.of(Expense.builder()
                        .id(UUID.randomUUID()).title("Cơm trưa").amount(new BigDecimal("100000"))
                        .paidByUserId(headUser.getId().toString()).expenseDate(today.minusDays(2)).build()));
        when(settlementBillRepository.findByUserId(headUser.getId())).thenReturn(List.of());
        when(settlementRepository.findByFamilyId(family.getId())).thenReturn(List.of());
        when(personalAssetRepository.findByUserId(headUser.getId()))
                .thenReturn(List.of(PersonalAsset.builder().id(assetId).name("Vàng SJC").build()));
        when(assetTransactionRepository.findTop10ByUserIdOrderByTransactionDateDescCreatedAtDesc(headUser.getId()))
                .thenReturn(List.of(AssetTransaction.builder()
                        .id(UUID.randomUUID()).assetId(assetId).type(AssetTransactionType.DEPOSIT)
                        .amountDelta(new BigDecimal("5000000")).transactionDate(today).build()));

        SystemOverviewResponse summary = service.getSummary(headUser);

        assertThat(summary.getRecentActivities()).hasSize(2);
        assertThat(summary.getRecentActivities().get(0).getSource()).isEqualTo("WEALTH");
        assertThat(summary.getRecentActivities().get(0).getTitle()).contains("Vàng SJC");
        assertThat(summary.getRecentActivities().get(1).getSource()).isEqualTo("FAMILY");
    }

    @Test
    @DisplayName("computeDaysUntilBilling calculates remaining days across month boundaries")
    void computeDaysUntilBilling_handlesMonthRollover() {
        assertThat(SystemOverviewService.computeDaysUntilBilling(LocalDate.of(2026, 12, 20), 25)).isEqualTo(5);
        assertThat(SystemOverviewService.computeDaysUntilBilling(LocalDate.of(2026, 12, 26), 10)).isEqualTo(15);
    }
}
