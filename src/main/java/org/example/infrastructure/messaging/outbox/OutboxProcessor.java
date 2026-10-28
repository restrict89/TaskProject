package org.example.infrastructure.messaging.outbox;

import org.example.domain.OutboxEvent;
import org.example.repository.OutboxEventRepository;
import org.springframework.stereotype.Service;

import java.util.Objects;

@Service
public class OutboxProcessor {
    private final OutboxEventRepository outboxEventRepository;
    private final OutboxEventProcessor outboxEventProcessor;

    public OutboxProcessor(
            OutboxEventRepository outboxEventRepository,
            OutboxEventProcessor outboxEventProcessor
    ) {
        this.outboxEventRepository = Objects.requireNonNull(
                outboxEventRepository, "outboxEventRepository"
        );
        this.outboxEventProcessor = Objects.requireNonNull(
                outboxEventProcessor, "outboxEventProcessor"
        );
    }

    public void processPendingEvents() {
        RuntimeException firstException = null;

        for (OutboxEvent event :
                outboxEventRepository.findByProcessedAtIsNullOrderByCreatedAtAscIdAsc()) {
            try {
                outboxEventProcessor.process(event.getId());
            } catch (RuntimeException exception) {
                if (firstException == null) {
                    firstException = exception;
                } else {
                    firstException.addSuppressed(exception);
                }
            }
        }

        if (firstException != null) {
            throw firstException;
        }
    }
}
