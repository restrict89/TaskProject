package org.example.specification;

import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.example.domain.Project;
import org.example.domain.Task;
import org.springframework.data.jpa.domain.Specification;

public final class ProjectSpecifications {

    private ProjectSpecifications() {
    }

    public static Specification<Project> hasTasks() {
        return (root, query, cb) -> {
            query.distinct(true);
            root.join("tasks");
            return cb.conjunction();
        };
    }

    public static Specification<Project> hasNoTasks() {
        return (root, query, cb) -> {
            query.distinct(true);
            Join<Project, Task> task = root.join("tasks", JoinType.LEFT);
            return cb.isNull(task.get("id"));
        };
    }

    public static Specification<Project> hasNoTasksUsingExists() {
        return (root, query, cb) -> {
            Subquery<Integer> subquery = query.subquery(Integer.class);
            Root<Task> task = subquery.from(Task.class);
            subquery.select(cb.literal(1))
                    .where(cb.equal(task.get("project").get("id"), root.get("id")));

            return cb.not(cb.exists(subquery));
        };
    }
}
