package org.example.application.command.processing;

import lombok.extern.slf4j.Slf4j;
import org.example.application.command.TaskCommand;
import org.springframework.stereotype.Component;

import java.util.Objects;

@Slf4j
@Component
public class LoggingProcessor implements CommandProcessor {
    @Override
    public void process(
            TaskCommand command,
            CommandProcessingChain chain
    ) {
        Objects.requireNonNull(command, "command cannot be null");
        Objects.requireNonNull(command.commandId(), "commandId cannot be null");
        Objects.requireNonNull(chain, "chain cannot be null");

        log.info("Processing command: {}, id: {}",
                command.getClass().getSimpleName(),
                command.commandId());
        try {
            chain.proceed(command);
            log.info("Command completed, id: {}", command.commandId() );
        } catch (RuntimeException ex) {
            log.error("Command failed, id: {}", command.commandId(), ex);
            throw ex;
        }
    }
}
