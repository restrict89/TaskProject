package org.example.application.command.processing;

import org.example.application.command.TaskCommand;

public interface CommandProcessor {

    void process(
            TaskCommand command,
            CommandProcessingChain chain
    );
}
