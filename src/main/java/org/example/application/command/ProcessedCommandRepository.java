package org.example.application.command;

import java.util.UUID;

public interface ProcessedCommandRepository {

    boolean tryRegister(UUID commandId);
}
