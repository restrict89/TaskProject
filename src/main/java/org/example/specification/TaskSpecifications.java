package org.example.specification;

import jakarta.persistence.criteria.Join;
import org.example.domain.Project;
import org.example.domain.Task;
import org.example.domain.TaskStatus;
import org.example.domain.User;
import org.springframework.data.jpa.domain.Specification;

import java.util.Locale;
import java.util.UUID;

public final class TaskSpecifications {
    private TaskSpecifications() {
    }

    public static Specification<Task> hasStatus(TaskStatus status) {
        return (root, query, criteriaBuilder) -> status == null
                ? null
                : criteriaBuilder.equal(root.get("status"), status);
    }

    public static Specification<Task> hasAssignee(UUID assigneeId) {
        return (root, query, criteriaBuilder) -> assigneeId == null
                ? null
                : criteriaBuilder.equal(root.get("assignee").get("id"), assigneeId);
    }

    public static Specification<Task> projectOwnedBy(UUID ownerId) {
        return (root, query, criteriaBuilder) -> {
            if (ownerId == null) {
                return null;
            }

            Join<Task, Project> project = root.join("project");
            return criteriaBuilder.equal(
                    project.get("owner").get("id"),
                    ownerId);
        };
    }

    public static Specification<Task> assigneeNameContains(String assigneeName) {
        return (root, query, criteriaBuilder) -> {
            if (assigneeName == null || assigneeName.isBlank()) {
                return null;
            }

            Join<Task, User> assignee = root.join("assignee");

            String pattern = "%" +
                    assigneeName.trim().toLowerCase(Locale.ROOT) +
                    "%";

            return criteriaBuilder.like(
                    criteriaBuilder.lower(assignee.get("name")),
                    pattern
            );
        };
    }
}
