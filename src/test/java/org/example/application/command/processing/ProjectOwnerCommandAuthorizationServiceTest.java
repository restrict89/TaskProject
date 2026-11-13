package org.example.application.command.processing;

import org.example.application.command.AssignTaskCommand;
import org.example.application.command.CompleteTaskCommand;
import org.example.domain.User;
import org.example.repository.TaskRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProjectOwnerCommandAuthorizationServiceTest {
    @Mock private TaskRepository repository;

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void shouldAllowOwnerToAssignAndComplete() {
        var owner = new User("Owner", "owner@example.com");
        var task = owner.createProject("Project").addTask("Task", "Description");
        when(repository.findByIdWithProjectAndAssignee(task.getId())).thenReturn(Optional.of(task));
        authenticate(owner.getEmail());
        var service = new ProjectOwnerCommandAuthorizationService(repository);

        assertThatCode(() -> {
            service.checkAccess(new AssignTaskCommand(UUID.randomUUID(), task.getId(), owner.getId()));
            service.checkAccess(new CompleteTaskCommand(UUID.randomUUID(), task.getId()));
        }).doesNotThrowAnyException();
    }

    @Test
    void shouldDenyOtherUser() {
        var task = new User("Owner", "owner@example.com")
                .createProject("Project").addTask("Task", "Description");
        when(repository.findByIdWithProjectAndAssignee(task.getId())).thenReturn(Optional.of(task));
        authenticate("other@example.com");

        assertThatThrownBy(() -> new ProjectOwnerCommandAuthorizationService(repository)
                .checkAccess(new CompleteTaskCommand(UUID.randomUUID(), task.getId())))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void shouldDenyUnauthenticatedUserWithoutDatabaseLookup() {
        SecurityContextHolder.clearContext();
        assertThatThrownBy(() -> new ProjectOwnerCommandAuthorizationService(repository)
                .checkAccess(new CompleteTaskCommand(UUID.randomUUID(), UUID.randomUUID())))
                .isInstanceOf(AccessDeniedException.class);
        verifyNoInteractions(repository);
    }

    private static void authenticate(String email) {
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(email, null, List.of()));
    }
}
