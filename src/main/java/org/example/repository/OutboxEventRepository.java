package org.example.repository;

import org.example.domain.OutboxEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface OutboxEventRepository extends JpaRepository<OutboxEvent, UUID> {
    List<OutboxEvent> findByProcessedAtIsNullOrderByCreatedAtAscIdAsc();

    @Query(value = """
            SELECT *
            FROM outbox_events
            WHERE event_type = 'TASK_ASSIGNED'
              AND payload ->> 'taskId' = :taskId
            """, nativeQuery = true)
    List<OutboxEvent> findTaskAssignedEvents(@Param("taskId") String taskId);

    @Query(value = """
            SELECT *
            FROM outbox_events
            WHERE event_type = 'TASK_COMPLETED'
              AND payload ->> 'taskId' = :taskId
            """, nativeQuery = true)
    List<OutboxEvent> findTaskCompletedEvents(@Param("taskId") String taskId);
}
