package com.finflow.core.wealth.service;

import com.finflow.core.exception.WealthException;
import com.finflow.core.family.domain.User;
import com.finflow.core.wealth.domain.PersonalAsset;
import com.finflow.core.wealth.domain.WealthRiskProfile;
import com.finflow.core.wealth.dto.RebalancePlanResponse;
import com.finflow.core.wealth.dto.RiskProfileRequest;
import com.finflow.core.wealth.dto.RiskProfileResponse;
import com.finflow.core.wealth.enums.AssetAllocationGroup;
import com.finflow.core.wealth.enums.AssetType;
import com.finflow.core.wealth.enums.MascotProfileType;
import com.finflow.core.wealth.repository.PersonalAssetRepository;
import com.finflow.core.wealth.repository.WealthRiskProfileRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;

@ExtendWith(MockitoExtension.class)
class WealthRiskProfileServiceTest {

    @Mock
    private WealthRiskProfileRepository riskProfileRepository;
    @Mock
    private PersonalAssetRepository assetRepository;

    @InjectMocks
    private WealthRiskProfileService service;

    private User user;
    private WealthRiskProfile stored;
    private List<PersonalAsset> userAssets = List.of();

    @BeforeEach
    void setUp() {
        user = User.builder().id(UUID.randomUUID()).email("owner@gmail.com").build();
        stored = null;
        userAssets = List.of();

        lenient().when(riskProfileRepository.findByUserId(user.getId())).thenAnswer(inv -> Optional.ofNullable(stored));
        lenient().when(riskProfileRepository.save(any(WealthRiskProfile.class))).thenAnswer(inv -> {
            stored = inv.getArgument(0);
            if (stored.getId() == null) stored.setId(UUID.randomUUID());
            return stored;
        });
        lenient().when(assetRepository.findByUserIdAndArchivedFalse(user.getId())).thenAnswer(inv -> userAssets);
    }

    @Test
    @DisplayName("MascotProfileType.fromScore maps all 5 boundary bands accurately")
    void mascotFromScore_boundaries() {
        assertThat(MascotProfileType.fromScore(0)).isEqualTo(MascotProfileType.TURTLE_CONSERVATIVE);
        assertThat(MascotProfileType.fromScore(20)).isEqualTo(MascotProfileType.TURTLE_CONSERVATIVE);
        assertThat(MascotProfileType.fromScore(21)).isEqualTo(MascotProfileType.BEAVER_CAUTIOUS);
        assertThat(MascotProfileType.fromScore(40)).isEqualTo(MascotProfileType.BEAVER_CAUTIOUS);
        assertThat(MascotProfileType.fromScore(41)).isEqualTo(MascotProfileType.OWL_BALANCED);
        assertThat(MascotProfileType.fromScore(60)).isEqualTo(MascotProfileType.OWL_BALANCED);
        assertThat(MascotProfileType.fromScore(61)).isEqualTo(MascotProfileType.FOX_GROWTH);
        assertThat(MascotProfileType.fromScore(80)).isEqualTo(MascotProfileType.FOX_GROWTH);
        assertThat(MascotProfileType.fromScore(81)).isEqualTo(MascotProfileType.EAGLE_AGGRESSIVE);
        assertThat(MascotProfileType.fromScore(100)).isEqualTo(MascotProfileType.EAGLE_AGGRESSIVE);
    }

    @Test
    @DisplayName("saveProfile scores 7 answers to 0 -> TURTLE and 28 -> EAGLE")
    void saveProfile_extremesMapToCorrectMascots() {
        RiskProfileResponse turtle = service.saveProfile(user, RiskProfileRequest.builder()
                .answers(List.of(0, 0, 0, 0, 0, 0, 0)).build());
        assertThat(turtle.isConfigured()).isTrue();
        assertThat(turtle.getRiskScore()).isEqualTo(0);
        assertThat(turtle.getMascotType()).isEqualTo(MascotProfileType.TURTLE_CONSERVATIVE);

        RiskProfileResponse eagle = service.saveProfile(user, RiskProfileRequest.builder()
                .answers(List.of(4, 4, 4, 4, 4, 4, 4)).build());
        assertThat(eagle.getRiskScore()).isEqualTo(100);
        assertThat(eagle.getMascotType()).isEqualTo(MascotProfileType.EAGLE_AGGRESSIVE);
    }

    @Test
    @DisplayName("saveProfile rejects incomplete survey answers or custom target not summing to 100%")
    void saveProfile_invalidInputs_throw() {
        assertThatThrownBy(() -> service.saveProfile(user, RiskProfileRequest.builder()
                .answers(List.of(1, 2, 3)).build()))
                .isInstanceOf(WealthException.class);

        Map<AssetAllocationGroup, BigDecimal> badTarget = new EnumMap<>(AssetAllocationGroup.class);
        badTarget.put(AssetAllocationGroup.DEFENSIVE, new BigDecimal("50"));
        badTarget.put(AssetAllocationGroup.INCOME_HEDGE, new BigDecimal("20"));
        badTarget.put(AssetAllocationGroup.GROWTH, new BigDecimal("20"));
        badTarget.put(AssetAllocationGroup.ALTERNATIVE, new BigDecimal("0")); // sum = 90 != 100

        assertThatThrownBy(() -> service.saveProfile(user, RiskProfileRequest.builder()
                .answers(List.of(2, 2, 2, 2, 2, 2, 2))
                .customTargetAllocation(badTarget)
                .build()))
                .isInstanceOf(WealthException.class)
                .hasMessageContaining("100%");
    }

    @Test
    @DisplayName("Smart Rebalancing allocates newCash exclusively to deficit groups and sums exactly to newCash")
    void smartRebalance_allocatesExactNewCashToDeficitGroups() {
        // Portfolio: 100% CASH (100tr), Target OWL_BALANCED: 30% DEFENSIVE, 25% INCOME_HEDGE, 35% GROWTH, 10% ALTERNATIVE
        userAssets = List.of(PersonalAsset.builder()
                .id(UUID.randomUUID())
                .userId(user.getId())
                .name("Tiền mặt")
                .assetType(AssetType.CASH)
                .currentValue(new BigDecimal("100000000"))
                .build());

        RiskProfileResponse saved = service.saveProfile(user, RiskProfileRequest.builder()
                .answers(List.of(2, 2, 2, 2, 2, 2, 2)).build());

        assertThat(saved.getMascotType()).isEqualTo(MascotProfileType.OWL_BALANCED);
        assertThat(saved.isRebalanceNeeded()).isTrue(); // DEFENSIVE drift = +70% >= 10%

        BigDecimal newCash = new BigDecimal("10000000");
        RebalancePlanResponse plan = service.calculateRebalancePlan(user, newCash);

        BigDecimal allocatedTotal = plan.getItems().stream()
                .map(RebalancePlanResponse.RebalanceItem::getSuggestedAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        assertThat(allocatedTotal).isEqualByComparingTo(newCash);
        // DEFENSIVE is already overweight (100% vs 30%), so it should receive 0 new cash
        RebalancePlanResponse.RebalanceItem defensive = plan.getItems().stream()
                .filter(i -> i.getGroup() == AssetAllocationGroup.DEFENSIVE)
                .findFirst().orElseThrow();
        assertThat(defensive.getSuggestedAmount()).isEqualByComparingTo("0");

        // GROWTH has the largest deficit (35% target vs 0% actual) -> gets largest share
        RebalancePlanResponse.RebalanceItem growth = plan.getItems().stream()
                .filter(i -> i.getGroup() == AssetAllocationGroup.GROWTH)
                .findFirst().orElseThrow();
        assertThat(growth.getSuggestedAmount()).isGreaterThan(BigDecimal.ZERO);
    }
}
