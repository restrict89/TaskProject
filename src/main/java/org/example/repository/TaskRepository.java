package org.example.repository;

import jakarta.persistence.LockModeType;
import org.example.domain.Task;
import org.example.domain.TaskStatus;
import org.example.domain.User;
import org.example.dto.TaskSummary;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TaskRepository extends JpaRepository<Task, UUID>, JpaSpecificationExecutor<Task> {

    @Query("""
            SELECT t
            FROM Task t
            JOIN FETCH t.project
            LEFT JOIN FETCH t.assignee
            WHERE t.id = :taskId
            """)
    Optional<Task> findByIdWithProjectAndAssignee(@Param("taskId") UUID taskId);

    @Query("""
            SELECT t
            FROM Task t
            JOIN FETCH t.project p
            LEFT JOIN FETCH t.assignee
            WHERE p.id = :projectId
            ORDER BY t.title ASC
            """)
    List<Task> findByProjectIdWithProjectAndAssignee(@Param("projectId") UUID projectId);

    List<Task> findByAssignee(User assignee);

    @Query("""
            SELECT t
            FROM Task t
            JOIN t.project p
            JOIN p.owner o
            WHERE o.id = :ownerId
            """)
    List<Task> findTasksByProjectOwner(@Param("ownerId") UUID ownerId);

    @Query("""
            SELECT t
            FROM Task t
            JOIN t.project p
            JOIN p.owner o
            WHERE o.id = :ownerId
                    and t.status = :status
            ORDER BY t.title ASC
            """)
    List<Task> findTodoTasksByProjectOwner(
            @Param("ownerId") UUID ownerId,
            @Param("status") TaskStatus status
    );

    @EntityGraph(attributePaths = {"project", "assignee"})
    List<Task> findByStatus(TaskStatus status);

    @EntityGraph(attributePaths = {"project", "assignee"})
    Page<Task> findByProjectId(UUID projectId, Pageable pageable);

    @Query("""
            SELECT new org.example.dto.TaskSummary(
                t.title, t.status, p.name, a.name
                        )
            FROM Task t
            JOIN t.project p
            LEFT JOIN t.assignee a
            """)
    List<TaskSummary> findTaskSummaries();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM Task t WHERE t.id = :id")
    Optional<Task> findByIdForUpdate(@Param("id") UUID id);

    @Query("""
            SELECT t
            FROM Task t
            JOIN t.assignee u
            WHERE t.project.id = :projectId
              AND u.email = :email
            """)
    Page<Task> findTasksByProjectAndAssigneeEmail(
            @Param("projectId") UUID projectId,
            @Param("email") String email,
            Pageable pageable
    );

    long countByProjectId(UUID projectId);
}
