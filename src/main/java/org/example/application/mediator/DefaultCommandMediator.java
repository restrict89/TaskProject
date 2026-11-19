package org.example.application.mediator;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class DefaultCommandMediator implements CommandMediator {

    private final Map<Class<?>, CommandHandler<?, ?>> handlers;

    public DefaultCommandMediator(
            List<CommandHandler<?, ?>> handlers
    ) {
        Objects.requireNonNull(handlers, "handlers cannot be null");
        Map<Class<?>, CommandHandler<?, ?>> registry = new HashMap<>();
        for (CommandHandler<?, ?> handler : handlers) {
            Objects.requireNonNull(handler, "handler cannot be null");
            Class<?> commandType = Objects.requireNonNull(
                    handler.commandType(), "commandType cannot be null");
            if (registry.putIfAbsent(commandType, handler) != null) {
                throw new IllegalStateException("Duplicate command handler for: " + commandType.getName());
            }
        }
        this.handlers = Map.copyOf(registry);
    }

    @Override
    public <R> R send(Command<R> command) {
        throw new UnsupportedOperationException("Not implemented yet");
    }
}
