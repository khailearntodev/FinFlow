package com.finflow.core.wealth.service;

import com.finflow.core.exception.WealthException;
import com.finflow.core.family.domain.User;
import com.finflow.core.wealth.domain.FinancialGoal;
import com.finflow.core.wealth.domain.PersonalAsset;
import com.finflow.core.wealth.dto.FinancialGoalRequest;
import com.finflow.core.wealth.dto.FinancialGoalResponse;
import com.finflow.core.wealth.enums.GoalStatus;
import com.finflow.core.wealth.repository.FinancialGoalRepository;
import com.finflow.core.wealth.repository.PersonalAssetRepository;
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
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;

@ExtendWith(MockitoExtension.class)
class WealthGoalServiceTest {
    private static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh");

    @Mock
    private FinancialGoalRepository goalRepository;
    @Mock
    private PersonalAssetRepository assetRepository;

    @InjectMocks
    private WealthGoalService service;

    private User owner;
    private User stranger;
    private final List<FinancialGoal> store = new ArrayList<>();

    @BeforeEach
    void setUp() {
        owner = User.builder().id(UUID.randomUUID()).email("owner@gmail.com").build();
        stranger = User.builder().id(UUID.randomUUID()).email("stranger@gmail.com").build();
        store.clear();

        lenient().when(goalRepository.save(any(FinancialGoal.class))).thenAnswer(inv -> {
            FinancialGoal g = inv.getArgument(0);
            if (g.getId() == null) g.setId(UUID.randomUUID());
            if (!store.contains(g)) store.add(g);
            return g;
        });
        lenient().when(goalRepository.findByUserIdOrderByCreatedAtDesc(any())).thenAnswer(inv ->
                store.stream().filter(g -> g.getUserId().equals(inv.getArgument(0))).toList());
        lenient().when(goalRepository.findByIdAndUserId(any(), any())).thenAnswer(inv ->
                store.stream().filter(g -> g.getId().equals(inv.getArgument(0)) && g.getUserId().equals(inv.getArgument(1))).findFirst());
        lenient().when(assetRepository.findByUserIdAndArchivedFalse(any())).thenReturn(List.of());
    }

    @Test
    @DisplayName("createGoal computes progress, remaining amount, estimated months, and behindSchedule")
    void createGoal_computesMetricsAndScheduleWarning() {
        FinancialGoalResponse res = service.createGoal(owner, FinancialGoalRequest.builder()
                .name("Mua xe máy")
                .targetAmount(new BigDecimal("60000000"))
                .currentSavedAmount(new BigDecimal("15000000"))
                .monthlyContribution(new BigDecimal("3000000"))
                .targetDate(LocalDate.now(VN).plusMonths(10))
                .build());

        assertThat(res.getProgressPercent()).isEqualByComparingTo("25.0");
        assertThat(res.getRemainingAmount()).isEqualByComparingTo("45000000");
        assertThat(res.getEstimatedMonthsToGoal()).isEqualTo(15);
        assertThat(res.getRequiredMonthly()).isEqualByComparingTo("4500000");
        assertThat(res.isBehindSchedule()).isTrue();
    }

    @Test
    @DisplayName("Goal linked to personal assets auto-sums their current values as effectiveSavedAmount")
    void createGoal_linkedAssets_autoSumsBalance() {
        UUID a1 = UUID.randomUUID();
        UUID a2 = UUID.randomUUID();
        lenient().when(assetRepository.findByUserIdAndArchivedFalse(owner.getId())).thenReturn(List.of(
                PersonalAsset.builder().id(a1).userId(owner.getId()).currentValue(new BigDecimal("30000000")).build(),
                PersonalAsset.builder().id(a2).userId(owner.getId()).currentValue(new BigDecimal("20000000")).build()
        ));

        FinancialGoalResponse res = service.createGoal(owner, FinancialGoalRequest.builder()
                .name("Quỹ dự phòng")
                .targetAmount(new BigDecimal("50000000"))
                .linkedAssetIds(List.of(a1, a2))
                .build());

        assertThat(res.getEffectiveSavedAmount()).isEqualByComparingTo("50000000");
        assertThat(res.getProgressPercent()).isEqualByComparingTo("100.0");
        assertThat(res.getStatus()).isEqualTo(GoalStatus.COMPLETED);
    }

    @Test
    @DisplayName("Another user cannot update or delete someone else's goal")
    void stranger_cannotModifyGoal() {
        FinancialGoalResponse created = service.createGoal(owner, FinancialGoalRequest.builder()
                .name("Quỹ riêng").targetAmount(new BigDecimal("10000000")).build());

        assertThatThrownBy(() -> service.deleteGoal(stranger, created.getId()))
                .isInstanceOf(WealthException.class);
    }
}
