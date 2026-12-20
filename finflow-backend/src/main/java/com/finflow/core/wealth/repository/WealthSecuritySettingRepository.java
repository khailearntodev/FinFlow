package com.finflow.core.wealth.repository;

import com.finflow.core.wealth.domain.WealthSecuritySetting;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface WealthSecuritySettingRepository extends JpaRepository<WealthSecuritySetting, UUID> {
    Optional<WealthSecuritySetting> findByUserId(UUID userId);
}
