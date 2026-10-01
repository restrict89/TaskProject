package org.example.repository;

import org.example.domain.Task;
import org.example.domain.TaskStatus;
import org.example.domain.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface TaskRepository extends JpaRepository<Task, UUID> {
    List<Task> findByStatus(TaskStatus status);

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
}
