package org.example.application.command;

import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;

public class IdempotentCommandExecutor {
    private final ProcessedCommandRepository repository;

    public IdempotentCommandExecutor(ProcessedCommandRepository repository) {
        this.repository = Objects.requireNonNull(repository, "repository");
    }

    @Transactional
    public <T extends TaskCommand> void execute(
            T command,
            CommandHandler<T> handler
    ) {
        Objects.requireNonNull(command, "command");
        Objects.requireNonNull(handler, "handler");

        if (repository.tryRegister(command.commandId())) {
            handler.handle(command);
        }
    }
}
