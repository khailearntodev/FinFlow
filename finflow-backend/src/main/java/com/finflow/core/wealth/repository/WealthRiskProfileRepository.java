package com.finflow.core.wealth.repository;

import com.finflow.core.wealth.domain.WealthRiskProfile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface WealthRiskProfileRepository extends JpaRepository<WealthRiskProfile, UUID> {
    Optional<WealthRiskProfile> findByUserId(UUID userId);
}
