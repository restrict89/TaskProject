package org.example.application.command.processing;

import org.example.application.command.TaskCommand;

import java.util.List;
import java.util.Objects;

public class DefaultCommandProcessingChain implements  CommandProcessingChain {
    private final List<CommandProcessor> processors;
    private int currentIndex = 0;

    public DefaultCommandProcessingChain(List<CommandProcessor> processors) {
        this.processors = List.copyOf(
                Objects.requireNonNull(processors, "processors")
        );
    }
    @Override
    public void proceed(TaskCommand command) {
        Objects.requireNonNull(command, "command cannot be null");

      if (currentIndex < processors.size()) {
            CommandProcessor commandProcessor = processors.get(currentIndex++);
            commandProcessor.process(command, this);
      }
    }
}
