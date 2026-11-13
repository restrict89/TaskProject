package org.example.application.command.processing;

import org.example.application.command.ExecutionProcessor;
import org.example.application.command.TaskCommand;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Objects;

@Service
public class CommandProcessingService {

    private final List<CommandProcessor> processors;

    public CommandProcessingService(
            ValidationProcessor validation,
            AuthorizationProcessor authorization,
            LoggingProcessor logging,
            ExecutionProcessor execution
    ) {
        this.processors = List.of(validation, authorization, logging, execution);
    }

    public void process(TaskCommand command) {
        Objects.requireNonNull(command, "command cannot be null");

        DefaultCommandProcessingChain chain = new DefaultCommandProcessingChain(processors);
        chain.proceed(command);
    }
}
