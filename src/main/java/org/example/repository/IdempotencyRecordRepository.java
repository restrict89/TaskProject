package org.example.repository;

import org.example.domain.IdempotencyRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface IdempotencyRecordRepository extends JpaRepository<IdempotencyRecord, String> {
    @Modifying
    @Query(value = """
            INSERT INTO idempotency_records (idempotency_key, request_hash)
            VALUES (:key, :requestHash)
            ON CONFLICT (idempotency_key) DO NOTHING
            """, nativeQuery = true
    )
    int insertIfAbsent(@Param("key") String key, @Param("requestHash") String requestHash);
}
