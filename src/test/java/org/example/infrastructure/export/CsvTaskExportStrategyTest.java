package org.example.infrastructure.export;

import org.example.application.export.ExportFormat;
import org.example.domain.User;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CsvTaskExportStrategyTest {
    private final CsvTaskExportStrategy strategy = new CsvTaskExportStrategy();

    @Test
    void exportsOnlyDtoFieldsInTaskOrder() {
        var owner = new User("Owner", "owner@example.com");
        var project = owner.createProject("Private project");
        var first = project.addTask("Первая задача", "Private description");
        first.assignTo(owner);
        first.startProgress();
        var second = project.addTask("Second task", "Other description");

        String csv = new String(strategy.export(List.of(first, second)), StandardCharsets.UTF_8);

        assertThat(csv).isEqualTo("id,title,status\r\n"
                + first.getId() + ",Первая задача,IN_PROGRESS\r\n"
                + second.getId() + ",Second task,TODO\r\n");
        assertThat(strategy.format()).isEqualTo(ExportFormat.CSV);
    }

    @ParameterizedTest
    @MethodSource("titles")
    void escapesCsvTitles(String title, String expectedCell) {
        var project = new User("Owner", "owner@example.com").createProject("Project");
        var task = project.addTask(title, "Not exported");

        String csv = new String(strategy.export(List.of(task)), StandardCharsets.UTF_8);

        assertThat(csv).isEqualTo("id,title,status\r\n" + task.getId() + "," + expectedCell + ",TODO\r\n");
    }

    static Stream<Arguments> titles() {
        return Stream.of(
                Arguments.of("Simple title", "Simple title"),
                Arguments.of("One, two", "\"One, two\""),
                Arguments.of("Say \"hello\"", "\"Say \"\"hello\"\"\""),
                Arguments.of("First\nSecond", "\"First\nSecond\""),
                Arguments.of("First\rSecond", "\"First\rSecond\""),
                Arguments.of("Привет, \"мир\"\r\n🌍", "\"Привет, \"\"мир\"\"\r\n🌍\""));
    }

    @Test
    void exportsHeaderForEmptyList() {
        assertThat(new String(strategy.export(List.of()), StandardCharsets.UTF_8))
                .isEqualTo("id,title,status\r\n");
    }

    @Test
    void rejectsNullList() {
        assertThatThrownBy(() -> strategy.export(null))
                .isInstanceOf(NullPointerException.class).hasMessage("tasks");
    }
}
