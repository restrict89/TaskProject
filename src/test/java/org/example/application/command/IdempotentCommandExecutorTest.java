package org.example.application.command;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;

import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class IdempotentCommandExecutorTest {
    @Mock
    private ProcessedCommandRepository repository;

    @Mock
    private CommandHandler<AssignTaskCommand> handler;

    @Test
    void shouldExecuteCommandOnlyOnce() {
        UUID commandId = UUID.fromString("11111111-1111-4111-8111-111111111111");
        var command = new AssignTaskCommand(commandId, UUID.randomUUID(), UUID.randomUUID());
        when(repository.tryRegister(commandId)).thenReturn(true, false);
        var executor = new IdempotentCommandExecutor(repository);

        executor.execute(command, handler);
        executor.execute(command, handler);

        verify(handler, times(1)).handle(command);
        verify(repository, times(2)).tryRegister(commandId);
    }
}
