package org.example.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SimpleTaskTest {
    @Test
    void shouldBuildNewTodoTasksWithUniqueIds() {
        var builder = SimpleTask.builder().title("Task").priority(TaskPriority.HIGH);

        var first = builder.build();
        var second = builder.build();

        assertThat(first.getId()).isNotNull().isNotEqualTo(second.getId());
        assertThat(second.getId()).isNotNull();
        assertThat(first.getTitle()).isEqualTo("Task");
        assertThat(first.getPriority()).isEqualTo(TaskPriority.HIGH);
        assertThat(first.getStatus()).isEqualTo(TaskStatus.TODO);
        assertThat(second.getStatus()).isEqualTo(TaskStatus.TODO);
        assertThat(first.getTags()).isEmpty();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t\n"})
    void shouldRejectMissingOrBlankTitle(String title) {
        assertThatThrownBy(() -> SimpleTask.builder()
                .title(title).priority(TaskPriority.LOW).build())
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("title must not be blank");
    }

    @Test
    void shouldRejectMissingPriority() {
        assertThatThrownBy(() -> SimpleTask.builder().title("Task").build())
                .isInstanceOf(NullPointerException.class).hasMessage("priority");
    }

    @Test
    void shouldCopyTagsAndProtectThemFromExternalChanges() {
        var sourceTags = new ArrayList<>(List.of("backend"));
        var builder = SimpleTask.builder().title("Task")
                .priority(TaskPriority.MEDIUM).tags(sourceTags);
        sourceTags.add("added before build");

        var task = builder.build();
        var second = builder.build();
        sourceTags.clear();
        builder.tags(List.of("replacement"));

        assertThat(task.getTags()).containsExactly("backend").isNotSameAs(sourceTags);
        assertThat(second.getTags()).containsExactly("backend").isNotSameAs(task.getTags());
        assertThatThrownBy(() -> task.getTags().add("changed"))
                .isInstanceOf(UnsupportedOperationException.class);
    }
}
