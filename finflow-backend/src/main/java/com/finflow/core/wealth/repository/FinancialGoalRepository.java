package com.finflow.core.wealth.repository;

import com.finflow.core.wealth.domain.FinancialGoal;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface FinancialGoalRepository extends JpaRepository<FinancialGoal, UUID> {
    List<FinancialGoal> findByUserIdOrderByCreatedAtDesc(UUID userId);

    Optional<FinancialGoal> findByIdAndUserId(UUID id, UUID userId);
}
