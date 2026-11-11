package org.example.application;

import org.example.domain.TaskPriority;
import org.example.domain.TaskStatus;
import org.example.domain.TaskTemplate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TaskCreationServiceTest {
    static Stream<TaskTemplateFactory> factories() {
        return Stream.of(new BackendTaskTemplateFactory(), new FrontendTaskTemplateFactory());
    }

    @ParameterizedTest
    @MethodSource("factories")
    void shouldCreateIndependentBugFixTasks(TaskTemplateFactory factory) {
        var service = new TaskCreationService(factory);
        var template = factory.createBugFixTemplate();

        var first = service.createBugFixTask();
        var second = service.createBugFixTask();

        assertThat(first.getId()).isNotNull().isNotEqualTo(second.getId());
        assertThat(second.getId()).isNotNull();
        assertThat(first.getStatus()).isEqualTo(TaskStatus.TODO);
        assertThat(second.getStatus()).isEqualTo(TaskStatus.TODO);
        assertThat(first.getTitle()).isEqualTo(template.getTitle());
        assertThat(first.getPriority()).isEqualTo(template.getPriority());
        assertThat(first.getTags()).isEqualTo(template.getTags());
        assertThat(second.getTags()).isEqualTo(first.getTags()).isNotSameAs(first.getTags());
    }

    @ParameterizedTest
    @MethodSource("factories")
    void shouldCreateFeatureTask(TaskTemplateFactory factory) {
        var template = factory.createFeatureTemplate();

        var task = new TaskCreationService(factory).createFeatureTask();

        assertThat(task.getId()).isNotNull();
        assertThat(task.getStatus()).isEqualTo(TaskStatus.TODO);
        assertThat(task.getTitle()).isEqualTo(template.getTitle());
        assertThat(task.getPriority()).isEqualTo(template.getPriority());
        assertThat(task.getTags()).isEqualTo(template.getTags());
    }

    @Test
    void shouldBuildBothTaskTypesFromCopiedTemplate() {
        var factory = mock(TaskTemplateFactory.class);
        var bugTemplate = mock(TaskTemplate.class);
        var featureTemplate = mock(TaskTemplate.class);
        when(factory.createBugFixTemplate()).thenReturn(bugTemplate);
        when(factory.createFeatureTemplate()).thenReturn(featureTemplate);
        when(bugTemplate.copy()).thenReturn(new TaskTemplate("Copied bug", TaskPriority.HIGH, List.of("bug")));
        when(featureTemplate.copy()).thenReturn(new TaskTemplate("Copied feature", TaskPriority.LOW, List.of("feature")));
        var service = new TaskCreationService(factory);

        var bug = service.createBugFixTask();
        var feature = service.createFeatureTask();

        assertThat(bug.getTitle()).isEqualTo("Copied bug");
        assertThat(bug.getPriority()).isEqualTo(TaskPriority.HIGH);
        assertThat(bug.getTags()).containsExactly("bug");
        assertThat(feature.getTitle()).isEqualTo("Copied feature");
        assertThat(feature.getPriority()).isEqualTo(TaskPriority.LOW);
        assertThat(feature.getTags()).containsExactly("feature");
        verify(bugTemplate).copy();
        verify(featureTemplate).copy();
    }
}
