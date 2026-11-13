package org.example.domain;

import org.example.exception.InvalidTaskStateException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.Locale;
import java.util.function.Consumer;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TaskStateTransitionTest {
    private enum TaskOperation {
        START,
        PAUSE,
        RESUME,
        COMPLETE,
        CANCEL,
        REOPEN
    }

    @ParameterizedTest(name = "{0}: {1} is forbidden")
    @MethodSource("invalidTransitions")
    void shouldRejectInvalidTransitions(TaskStatus initialStatus, TaskOperation operation) {
        Task task = createTaskInStatus(initialStatus);
        assertThat(task.getStatus()).isEqualTo(initialStatus);

        assertThatThrownBy(() -> execute(task, operation))
                .isInstanceOf(InvalidTaskStateException.class)
                .hasMessage("Cannot %s task in %s state",
                        operation.name().toLowerCase(Locale.ROOT), initialStatus);

        assertThat(task.getStatus()).isEqualTo(initialStatus);
    }

    static Stream<Arguments> invalidTransitions() {
        return Stream.of(TaskStatus.values())
                .flatMap(status -> Stream.of(TaskOperation.values())
                        .filter(operation -> !isAllowed(status, operation))
                        .map(operation -> Arguments.of(status, operation)));
    }

    private static boolean isAllowed(TaskStatus status, TaskOperation operation) {
        return switch (status) {
            case TODO -> operation == TaskOperation.START || operation == TaskOperation.CANCEL;
            case IN_PROGRESS -> operation == TaskOperation.PAUSE
                    || operation == TaskOperation.COMPLETE || operation == TaskOperation.CANCEL;
            case ON_HOLD -> operation == TaskOperation.RESUME || operation == TaskOperation.CANCEL;
            case DONE, CANCELLED -> operation == TaskOperation.REOPEN;
        };
    }

    private void execute(Task task, TaskOperation operation) {
        switch (operation) {
            case START -> task.startProgress();
            case PAUSE -> task.pause();
            case RESUME -> task.resume();
            case COMPLETE -> task.complete();
            case CANCEL -> task.cancel();
            case REOPEN -> task.reopen();
        }
    }

    @ParameterizedTest
    @MethodSource("validTransitions")
    void shouldAllowValidTransitions(
            TaskStatus initialStatus,
            Consumer<Task> operation,
            TaskStatus expectedStatus
    ) {
        Task task = createTaskInStatus(initialStatus);
        assertThat(task.getStatus()).isEqualTo(initialStatus);

        operation.accept(task);

        assertThat(task.getStatus()).isEqualTo(expectedStatus);
    }

    static Stream<Arguments> validTransitions() {
        return Stream.of(
                Arguments.of(TaskStatus.TODO, (Consumer<Task>) Task::startProgress, TaskStatus.IN_PROGRESS),
                Arguments.of(TaskStatus.TODO, (Consumer<Task>) Task::cancel, TaskStatus.CANCELLED),
                Arguments.of(TaskStatus.IN_PROGRESS, (Consumer<Task>) Task::pause, TaskStatus.ON_HOLD),
                Arguments.of(TaskStatus.IN_PROGRESS, (Consumer<Task>) Task::complete, TaskStatus.DONE),
                Arguments.of(TaskStatus.IN_PROGRESS, (Consumer<Task>) Task::cancel, TaskStatus.CANCELLED),
                Arguments.of(TaskStatus.ON_HOLD, (Consumer<Task>) Task::resume, TaskStatus.IN_PROGRESS),
                Arguments.of(TaskStatus.ON_HOLD, (Consumer<Task>) Task::cancel, TaskStatus.CANCELLED),
                Arguments.of(TaskStatus.DONE, (Consumer<Task>) Task::reopen, TaskStatus.TODO),
                Arguments.of(TaskStatus.CANCELLED, (Consumer<Task>) Task::reopen, TaskStatus.TODO)
        );
    }

    private Task createTaskInStatus(TaskStatus status) {
        User owner = new User("Owner", "owner@example.com");
        Project project = owner.createProject("Project");
        Task task = project.addTask("Task", "Description");

        switch (status) {
            case TODO -> { }
            case IN_PROGRESS -> task.startProgress();
            case ON_HOLD -> {
                task.startProgress();
                task.pause();
            }
            case DONE -> {
                task.startProgress();
                task.complete();
            }
            case CANCELLED -> task.cancel();
        }
        return task;
    }

    @Test
    void shouldStartTaskFromTodo() {
        User owner = new User("Owner", "owner@example.com");
        Project project = owner.createProject("Project");
        Task task = project.addTask("Task", "Description");
        assertThat(task.getStatus()).isEqualTo(TaskStatus.TODO);

        task.startProgress();

        assertThat(task.getStatus()).isEqualTo(TaskStatus.IN_PROGRESS);
    }

    @Test
    void shouldNotCompleteTaskFromTodo() {
        User owner = new User("Owner", "owner@example.com");
        Project project = owner.createProject("Project");
        Task task = project.addTask("Task", "Description");
        assertThat(task.getStatus()).isEqualTo(TaskStatus.TODO);

        assertThatThrownBy(task::complete)
                .isInstanceOf(InvalidTaskStateException.class)
                .hasMessage("Cannot complete task in TODO state");

        assertThat(task.getStatus()).isEqualTo(TaskStatus.TODO);
    }
}
