package com.finflow.core.wealth.service;

import com.finflow.core.exception.WealthException;
import com.finflow.core.family.domain.User;
import com.finflow.core.wealth.domain.PersonalLiability;
import com.finflow.core.wealth.dto.LiabilityRequest;
import com.finflow.core.wealth.dto.LiabilityResponse;
import com.finflow.core.wealth.enums.LiabilityType;
import com.finflow.core.wealth.repository.PersonalLiabilityRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class WealthLiabilityServiceTest {

    @Mock
    private PersonalLiabilityRepository liabilityRepository;
    @Mock
    private WealthAssetService wealthAssetService;

    @InjectMocks
    private WealthLiabilityService service;

    private User owner;
    private User stranger;
    private final List<PersonalLiability> store = new ArrayList<>();

    @BeforeEach
    void setUp() {
        owner = User.builder().id(UUID.randomUUID()).email("owner@gmail.com").build();
        stranger = User.builder().id(UUID.randomUUID()).email("stranger@gmail.com").build();
        store.clear();

        lenient().when(liabilityRepository.save(any(PersonalLiability.class))).thenAnswer(inv -> {
            PersonalLiability e = inv.getArgument(0);
            if (e.getId() == null) e.setId(UUID.randomUUID());
            if (!store.contains(e)) store.add(e);
            return e;
        });
        lenient().when(liabilityRepository.findByIdAndUserId(any(), any())).thenAnswer(inv ->
                store.stream().filter(l -> l.getId().equals(inv.getArgument(0)) && l.getUserId().equals(inv.getArgument(1))).findFirst());
        lenient().when(liabilityRepository.findByUserIdOrderByRemainingBalanceDesc(any())).thenAnswer(inv ->
                store.stream().filter(l -> l.getUserId().equals(inv.getArgument(0))).toList());
    }

    @Test
    @DisplayName("createLiability saves debt and refreshes NetWorthSnapshot")
    void createLiability_savesAndRefreshesSnapshot() {
        LiabilityResponse created = service.createLiability(owner, LiabilityRequest.builder()
                .name("Vay mua nhà")
                .lender("VCB")
                .liabilityType(LiabilityType.MORTGAGE)
                .remainingBalance(new BigDecimal("500000000"))
                .dueDayOfMonth(15)
                .build());

        assertThat(created.getRemainingBalance()).isEqualByComparingTo("500000000");
        verify(wealthAssetService).refreshSnapshot(owner.getId());
    }

    @Test
    @DisplayName("recordPayment subtracts payment and clamps remaining balance at zero")
    void recordPayment_subtractsAndClampsAtZero() {
        LiabilityResponse created = service.createLiability(owner, LiabilityRequest.builder()
                .name("Trả góp laptop")
                .remainingBalance(new BigDecimal("5000000"))
                .build());

        LiabilityResponse afterFirst = service.recordPayment(owner, created.getId(), new BigDecimal("2000000"));
        assertThat(afterFirst.getRemainingBalance()).isEqualByComparingTo("3000000");

        LiabilityResponse afterOverpay = service.recordPayment(owner, created.getId(), new BigDecimal("10000000"));
        assertThat(afterOverpay.getRemainingBalance()).isEqualByComparingTo("0");
    }

    @Test
    @DisplayName("Another user cannot pay or delete someone else's liability")
    void stranger_cannotModifyLiability() {
        LiabilityResponse created = service.createLiability(owner, LiabilityRequest.builder()
                .name("Thẻ tín dụng").remainingBalance(new BigDecimal("8000000")).build());

        assertThatThrownBy(() -> service.recordPayment(stranger, created.getId(), new BigDecimal("1000000")))
                .isInstanceOf(WealthException.class);
        assertThatThrownBy(() -> service.deleteLiability(stranger, created.getId()))
                .isInstanceOf(WealthException.class);
    }
}
