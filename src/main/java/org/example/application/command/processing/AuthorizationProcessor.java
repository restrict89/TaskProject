package org.example.application.command.processing;

import org.example.application.command.TaskCommand;
import org.springframework.stereotype.Component;

import java.util.Objects;

@Component
public class AuthorizationProcessor implements CommandProcessor {

    private final CommandAuthorizationService authorizationService;

    public AuthorizationProcessor(
            CommandAuthorizationService authorizationService
    ) {
        this.authorizationService = Objects.requireNonNull(authorizationService, "authorizationService must not be null");
    }

    @Override
    public void process(
            TaskCommand command,
            CommandProcessingChain chain
    ) {
        Objects.requireNonNull(command, "command");
        Objects.requireNonNull(chain, "chain");

        authorizationService.checkAccess(command);
        chain.proceed(command);
    }
}
