package com.finflow.core.wealth.repository;

import com.finflow.core.wealth.domain.AssetTransaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Repository
public interface AssetTransactionRepository extends JpaRepository<AssetTransaction, UUID> {
    List<AssetTransaction> findByAssetIdAndUserIdOrderByTransactionDateDescCreatedAtDesc(UUID assetId, UUID userId);

    List<AssetTransaction> findTop10ByUserIdOrderByTransactionDateDescCreatedAtDesc(UUID userId);

    List<AssetTransaction> findByUserIdAndTransactionDateBetween(UUID userId, LocalDate startDate, LocalDate endDate);

    void deleteByAssetIdAndUserId(UUID assetId, UUID userId);
}
