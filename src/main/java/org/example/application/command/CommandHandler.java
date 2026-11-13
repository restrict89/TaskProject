package org.example.application.command;

public interface CommandHandler <T extends TaskCommand> {
    Class<T> commandType();
    void handle(T command);
}
