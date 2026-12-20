package com.finflow.core.wealth.repository;

import com.finflow.core.wealth.domain.NetWorthSnapshot;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface NetWorthSnapshotRepository extends JpaRepository<NetWorthSnapshot, UUID> {
    Optional<NetWorthSnapshot> findByUserIdAndSnapshotYearAndSnapshotMonth(UUID userId, Integer year, Integer month);

    List<NetWorthSnapshot> findTop12ByUserIdOrderBySnapshotYearDescSnapshotMonthDesc(UUID userId);
}
