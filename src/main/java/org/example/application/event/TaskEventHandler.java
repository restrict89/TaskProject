package org.example.application.event;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.repository.ProcessedEventRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Slf4j
@RequiredArgsConstructor
public class TaskEventHandler {

    private final ProcessedEventRepository processedEventRepository;

    @Transactional
    public void handle(TaskCompletedEvent event) {
        int result = processedEventRepository.insertIfAbsent(event.eventId());
        if (result == 0) {
            log.debug("Skipping duplicate event: eventId={}", event.eventId());
            return;
        }

        log.info("Event processed successfully: eventId={}, taskId={}, assigneeId={}",
                event.eventId(), event.taskId(), event.assigneeId());
    }
}