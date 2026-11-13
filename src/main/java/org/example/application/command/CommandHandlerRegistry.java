package org.example.application.command;

import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
public class CommandHandlerRegistry {

    private final Map<Class<? extends TaskCommand>,
                CommandHandler<? extends TaskCommand>> handlers;

    public CommandHandlerRegistry(
            List<CommandHandler<? extends TaskCommand>> handlers
    ) {
        Objects.requireNonNull(handlers, "handlers cannot be null");
        Map<Class<? extends TaskCommand>, CommandHandler<? extends TaskCommand>> registry =
                handlers.stream()
                .map(handler -> Objects.requireNonNull(handler, "handler cannot be null"))
                .collect(Collectors.toMap(
                        handler -> Objects.requireNonNull(handler.commandType(), "commandType cannot be null"),
                        Function.identity(),
                        (first, second) -> {
                            throw new IllegalStateException(
                                    "Duplicate command handler for: " + first.commandType().getName());
                        },
                        HashMap::new
                ));
        this.handlers = Map.copyOf(registry);
    }

    public <T extends TaskCommand> CommandHandler<T> getHandler(
            Class<T> commandType
    ) {
        Objects.requireNonNull(commandType, "commandType cannot be null");
        @SuppressWarnings("unchecked")
        CommandHandler<T> handler = (CommandHandler<T>) handlers.get(commandType);
        if (handler == null) {
            throw new IllegalArgumentException("No command handler for: " + commandType.getName());
        }
        return handler;
    }
}
