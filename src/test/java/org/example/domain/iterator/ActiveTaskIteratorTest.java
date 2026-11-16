package org.example.domain.iterator;

import org.example.domain.Task;
import org.example.domain.TaskStatus;
import org.example.domain.Project;
import org.example.domain.User;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ActiveTaskIteratorTest {
    @Test
    void shouldSkipTaskCancelledAfterHasNext() {
        User owner = new User("Owner", "owner@example.com");
        Project project = owner.createProject("Project");
        Task first = project.addTask("First", "");
        Task second = project.addTask("Second", "");
        assertThat(first.getStatus()).isEqualTo(TaskStatus.TODO);
        assertThat(second.getStatus()).isEqualTo(TaskStatus.TODO);
        var iterator = new ActiveTaskIterator(List.of(first, second));
        assertThat(iterator.hasNext()).isTrue();

        first.cancel();

        assertThat(iterator.next()).isSameAs(second);
        assertThat(iterator.hasNext()).isFalse();
    }

    @Test
    void shouldSkipCompletedAndCancelledTasks() {
        User owner = new User("Owner", "owner@example.com");
        Project project = owner.createProject("Project");
        Task first = project.addTask("Task 1", "");
        Task second = project.addTask("Task 2", "");
        Task third = project.addTask("Task 3", "");
        Task fourth = project.addTask("Task 4", "");
        Task fifth = project.addTask("Task 5", "");
        second.startProgress();
        second.complete();
        third.startProgress();
        fourth.cancel();
        fifth.startProgress();
        fifth.pause();
        var iterator = new ActiveTaskIterator(List.of(first, second, third, fourth, fifth));
        List<Task> result = new ArrayList<>();

        while (iterator.hasNext()) {
            result.add(iterator.next());
        }

        assertThat(result)
                .extracting(Task::getTitle)
                .containsExactly("Task 1", "Task 3", "Task 5");
    }

    @Test
    void shouldReturnActiveTasksInOrderWithoutChangingSource() {
        var project = new User("Owner", "owner@example.com").createProject("Project");
        Task done = project.addTask("Done", "");
        done.startProgress();
        done.complete();
        Task todo = project.addTask("Todo", "");
        Task cancelled = project.addTask("Cancelled", "");
        cancelled.cancel();
        Task inProgress = project.addTask("In progress", "");
        inProgress.startProgress();
        Task onHold = project.addTask("On hold", "");
        onHold.startProgress();
        onHold.pause();
        var source = new ArrayList<>(List.of(done, todo, cancelled, inProgress, onHold, done));
        var iterator = new ActiveTaskIterator(source);

        assertThat(iterator.hasNext()).isTrue();
        assertThat(iterator.hasNext()).isTrue();
        assertThat(iterator.next()).isSameAs(todo);
        assertThat(iterator.next()).isSameAs(inProgress);
        assertThat(iterator.next()).isSameAs(onHold);
        assertThat(iterator.hasNext()).isFalse();
        assertThat(iterator.hasNext()).isFalse();
        assertThatThrownBy(iterator::next).isInstanceOf(NoSuchElementException.class);
        assertThat(source).containsExactly(done, todo, cancelled, inProgress, onHold, done);
    }

    @Test
    void shouldThrowWhenNoTasksAreActiveWithoutCallingHasNextFirst() {
        var project = new User("Owner", "owner@example.com").createProject("Project");
        Task done = project.addTask("Done", "");
        done.startProgress();
        done.complete();
        Task cancelled = project.addTask("Cancelled", "");
        cancelled.cancel();
        var iterator = new ActiveTaskIterator(List.of(done, cancelled));

        assertThatThrownBy(iterator::next).isInstanceOf(NoSuchElementException.class);
        assertThat(iterator.hasNext()).isFalse();
    }

    @Test
    void shouldHandleEmptyList() {
        var iterator = new ActiveTaskIterator(List.of());

        assertThat(iterator.hasNext()).isFalse();
        assertThatThrownBy(iterator::next).isInstanceOf(NoSuchElementException.class);
    }
}
