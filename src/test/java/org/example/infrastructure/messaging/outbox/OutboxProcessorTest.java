package org.example.infrastructure.messaging.outbox;

import org.example.domain.OutboxEvent;
import org.example.repository.OutboxEventRepository;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.example.testsupport.RepositoryTestSupport.repositoryProxy;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;

class OutboxProcessorTest {
    @Test
    void delegatesPendingEventsToSingleEventProcessor() {
        OutboxEvent firstEvent = new OutboxEvent("TASK_ASSIGNED", "{}");
        OutboxEvent secondEvent = new OutboxEvent("TASK_ASSIGNED", "{}");
        OutboxEventProcessor outboxEventProcessor = mock(OutboxEventProcessor.class);

        OutboxProcessor processor = new OutboxProcessor(
                outboxEventRepository(firstEvent, secondEvent),
                outboxEventProcessor
        );

        processor.processPendingEvents();

        var inOrder = inOrder(outboxEventProcessor);
        inOrder.verify(outboxEventProcessor).process(firstEvent.getId());
        inOrder.verify(outboxEventProcessor).process(secondEvent.getId());
    }

    private static OutboxEventRepository outboxEventRepository(OutboxEvent... events) {
        return repositoryProxy(OutboxEventRepository.class, invocation -> {
            if (invocation.method().getName().equals("findByProcessedAtIsNullOrderByCreatedAtAscIdAsc")) {
                return List.of(events);
            }
            throw new UnsupportedOperationException(invocation.method().getName());
        });
    }
}
