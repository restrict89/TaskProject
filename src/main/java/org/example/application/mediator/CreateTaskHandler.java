package org.example.application.mediator;

import java.util.UUID;

public final class CreateTaskHandler
        implements CommandHandler<CreateTaskCommand, UUID> {

    @Override
    public Class<CreateTaskCommand> commandType() {
        return CreateTaskCommand.class;
    }

    @Override
    public UUID handle(CreateTaskCommand command) {
        throw new UnsupportedOperationException("Not implemented yet");
    }
}
