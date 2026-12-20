package com.finflow.core.wealth.repository;

import com.finflow.core.wealth.domain.PersonalAsset;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface PersonalAssetRepository extends JpaRepository<PersonalAsset, UUID> {
    List<PersonalAsset> findByUserId(UUID userId);

    List<PersonalAsset> findByUserIdAndArchivedFalse(UUID userId);

    Optional<PersonalAsset> findByIdAndUserId(UUID id, UUID userId);

    List<PersonalAsset> findByArchivedFalseAndMaturityDate(LocalDate maturityDate);

    @Query("SELECT DISTINCT a.userId FROM PersonalAsset a WHERE a.archived = false")
    List<UUID> findDistinctActiveUserIds();
}
