package org.example.application.export;

import org.example.domain.Task;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TaskExportServiceTest {

    @ParameterizedTest
    @EnumSource(ExportFormat.class)
    void shouldDelegateToStrategyMatchingFormat(ExportFormat format) {
        TaskExportStrategy csv = strategy(ExportFormat.CSV);
        TaskExportStrategy json = strategy(ExportFormat.JSON);
        TaskExportService service = new TaskExportService(List.of(json, csv));
        List<Task> tasks = List.of(mock(Task.class), mock(Task.class));
        TaskExportStrategy selected = format == ExportFormat.CSV ? csv : json;
        TaskExportStrategy other = format == ExportFormat.CSV ? json : csv;
        byte[] expected = ("exported " + format).getBytes(StandardCharsets.UTF_8);
        when(selected.export(same(tasks))).thenReturn(expected);

        byte[] actual = service.export(format, tasks);

        assertThat(actual).isSameAs(expected);
        verify(selected).export(same(tasks));
        verify(other, never()).export(anyList());
    }

    @Test
    void shouldRejectFormatWithoutRegisteredStrategy() {
        TaskExportStrategy csv = strategy(ExportFormat.CSV);
        TaskExportService service = new TaskExportService(List.of(csv));

        assertThatThrownBy(() -> service.export(ExportFormat.JSON, List.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Unsupported export format: JSON");

        verify(csv, never()).export(anyList());
    }

    @Test
    void shouldRejectDuplicateStrategiesForSameFormat() {
        TaskExportStrategy first = strategy(ExportFormat.CSV);
        TaskExportStrategy second = strategy(ExportFormat.CSV);

        assertThatThrownBy(() -> new TaskExportService(List.of(first, second)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageStartingWith("Duplicate export strategy:");
    }

    private static TaskExportStrategy strategy(ExportFormat format) {
        TaskExportStrategy strategy = mock(TaskExportStrategy.class);
        when(strategy.format()).thenReturn(format);
        return strategy;
    }
}
