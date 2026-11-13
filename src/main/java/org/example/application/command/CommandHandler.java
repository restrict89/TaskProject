package org.example.application.command;

public interface CommandHandler <T extends TaskCommand> {
    void handle(T command);
}
