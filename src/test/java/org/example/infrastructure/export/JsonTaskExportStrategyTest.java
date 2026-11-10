package org.example.infrastructure.export;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.application.export.ExportFormat;
import org.example.domain.User;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JsonTaskExportStrategyTest {
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final JsonTaskExportStrategy strategy = new JsonTaskExportStrategy(objectMapper);

    @Test
    void exportsOnlyDtoFieldsInTaskOrder() throws Exception {
        var owner = new User("Owner", "owner@example.com");
        var project = owner.createProject("Private project");
        var first = project.addTask("First task", "Private description");
        first.assignTo(owner);
        first.startProgress();
        first.complete();
        var second = project.addTask("Second task", "Other description");

        var actual = objectMapper.readTree(strategy.export(List.of(first, second)));
        var expected = objectMapper.readTree("""
                [
                  {"id":"%s","title":"First task","status":"DONE"},
                  {"id":"%s","title":"Second task","status":"TODO"}
                ]
                """.formatted(first.getId(), second.getId()));

        assertThat(actual).isEqualTo(expected);
        assertThat(strategy.format()).isEqualTo(ExportFormat.JSON);
    }

    @Test
    void preservesUnicodeAndEscapesSpecialCharacters() throws Exception {
        String title = "Привет, \"мир\"\nСтрока\r\nПуть \\ файл\t🌍";
        var project = new User("Owner", "owner@example.com").createProject("Project");
        var task = project.addTask(title, "Not exported");

        String json = new String(strategy.export(List.of(task)), StandardCharsets.UTF_8);

        assertThat(objectMapper.readTree(json).get(0).get("title").asText()).isEqualTo(title);
    }

    @Test
    void exportsEmptyJsonArrayForEmptyList() {
        assertThat(new String(strategy.export(List.of()), StandardCharsets.UTF_8)).isEqualTo("[]");
    }

    @Test
    void rejectsNullList() {
        assertThatThrownBy(() -> strategy.export(null))
                .isInstanceOf(NullPointerException.class).hasMessage("tasks");
    }
}
