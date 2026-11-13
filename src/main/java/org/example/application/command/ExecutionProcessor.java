package org.example.application.command;

import org.example.application.command.processing.CommandProcessingChain;
import org.example.application.command.processing.CommandProcessor;
import org.springframework.stereotype.Component;

import java.util.Objects;

@Component
public class ExecutionProcessor implements CommandProcessor {

    private final CommandHandlerRegistry registry;
    private final IdempotentCommandExecutor executor;

    public ExecutionProcessor(
            CommandHandlerRegistry registry,
            IdempotentCommandExecutor executor
    ) {
        this.registry = Objects.requireNonNull(registry, "registry");
        this.executor = Objects.requireNonNull(executor, "executor");
    }

    @Override
    public void process(
            TaskCommand command,
            CommandProcessingChain chain
    ) {
        Objects.requireNonNull(command, "command cannot be null");
        Objects.requireNonNull(chain, "chain cannot be null");

        @SuppressWarnings("unchecked")
        CommandHandler<TaskCommand> handler =
                (CommandHandler<TaskCommand>) registry.getHandler(command.getClass());
        executor.execute(command, handler);
    }
}
