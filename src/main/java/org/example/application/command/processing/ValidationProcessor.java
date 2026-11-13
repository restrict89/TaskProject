package org.example.application.command.processing;

import org.example.application.command.TaskCommand;
import org.springframework.stereotype.Component;

import java.util.Objects;

@Component
public class ValidationProcessor implements CommandProcessor {

    @Override
    public void process(
            TaskCommand command,
            CommandProcessingChain chain
    ) {
        Objects.requireNonNull(command, "Command cannot be null");
        Objects.requireNonNull(command.commandId(), "commandId cannot be null");
        Objects.requireNonNull(chain, "Chain cannot be null");

        chain.proceed(command);
    }
}
