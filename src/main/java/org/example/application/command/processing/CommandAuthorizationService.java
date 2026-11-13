package org.example.application.command.processing;

import org.example.application.command.TaskCommand;

public interface CommandAuthorizationService {
    void checkAccess(TaskCommand command);
}
