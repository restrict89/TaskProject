package org.example.repository;

import org.example.domain.Project;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface ProjectRepository extends JpaRepository<Project, UUID>, JpaSpecificationExecutor<Project> {
    @Query(
            value = """
                    SELECT p.id
                    FROM Project p
                    """,
            countQuery = """
                    SELECT COUNT(p)
                    FROM Project p
                    """
    )
    Page<UUID> findProjectIds(Pageable pageable);

    @Query("SELECT DISTINCT p " +
            "FROM Project p " +
            "LEFT JOIN FETCH p.tasks " +
            "WHERE p.id IN :ids")
    List<Project> findAllWithTasksByIdIn(@Param("ids") List<UUID> ids);
}
