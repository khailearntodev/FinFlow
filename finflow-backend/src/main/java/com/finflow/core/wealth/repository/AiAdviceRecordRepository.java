package com.finflow.core.wealth.repository;

import com.finflow.core.wealth.domain.AiAdviceRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.ZonedDateTime;
import java.util.List;
import java.util.UUID;

@Repository
public interface AiAdviceRecordRepository extends JpaRepository<AiAdviceRecord, UUID> {
    List<AiAdviceRecord> findTop10ByUserIdOrderByCreatedAtDesc(UUID userId);

    long countByUserIdAndCreatedAtAfter(UUID userId, ZonedDateTime since);
}
