package org.example.application.command.processing;

import org.example.application.command.TaskCommand;

public interface CommandProcessingChain {

    void proceed(TaskCommand command);
}
