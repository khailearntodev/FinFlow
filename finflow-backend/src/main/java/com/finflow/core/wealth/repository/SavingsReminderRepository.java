package com.finflow.core.wealth.repository;

import com.finflow.core.wealth.domain.SavingsReminder;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface SavingsReminderRepository extends JpaRepository<SavingsReminder, UUID> {
    List<SavingsReminder> findByUserIdOrderByCreatedAtDesc(UUID userId);

    Optional<SavingsReminder> findByIdAndUserId(UUID id, UUID userId);

    List<SavingsReminder> findByEnabledTrue();
}
