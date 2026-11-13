package org.example.application.command.processing;

import org.example.application.command.TaskCommand;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;

@ExtendWith(MockitoExtension.class)
class DefaultCommandProcessingChainTest {
    @Mock
    private CommandProcessor validation;

    @Mock
    private CommandProcessor authorization;

    @Mock
    private CommandProcessor execution;

    @Mock
    private TaskCommand command;

    @Test
    void shouldExecuteProcessorsInOrder() {
        doAnswer(invocation -> {
            TaskCommand cmd = invocation.getArgument(0);
            CommandProcessingChain chain = invocation.getArgument(1);
            chain.proceed(cmd);
            return null;
        }).when(validation).process(any(), any());

        doAnswer(invocation -> {
            TaskCommand cmd = invocation.getArgument(0);
            CommandProcessingChain chain = invocation.getArgument(1);
            chain.proceed(cmd);
            return null;
        }).when(authorization).process(any(), any());

        var chain = new DefaultCommandProcessingChain(List.of(validation, authorization, execution));

        chain.proceed(command);

        InOrder inOrder = inOrder(validation, authorization, execution);
        inOrder.verify(validation).process(command, chain);
        inOrder.verify(authorization).process(command, chain);
        inOrder.verify(execution).process(command, chain);
        verifyNoMoreInteractions(validation, authorization, execution);
    }

    @Test
    void shouldStopChainWhenAuthorizationDenied() {
        doAnswer(invocation -> {
            TaskCommand cmd = invocation.getArgument(0);
            CommandProcessingChain chain = invocation.getArgument(1);
            chain.proceed(cmd);
            return null;
        }).when(validation).process(any(), any());

        doThrow(new AccessDeniedException("Access denied"))
                .when(authorization).process(any(), any());

        var chain = new DefaultCommandProcessingChain(List.of(validation, authorization, execution));

        assertThatThrownBy(() -> chain.proceed(command))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessage("Access denied");

        verifyNoInteractions(execution);
    }
}
