package com.finflow.core.wealth.repository;

import com.finflow.core.wealth.domain.PersonalLiability;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface PersonalLiabilityRepository extends JpaRepository<PersonalLiability, UUID> {
    List<PersonalLiability> findByUserIdOrderByRemainingBalanceDesc(UUID userId);

    Optional<PersonalLiability> findByIdAndUserId(UUID id, UUID userId);

    List<PersonalLiability> findByRemindByEmailTrueAndDueDayOfMonthIsNotNull();
}
