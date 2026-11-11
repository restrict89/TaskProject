package org.example.infrastructure.messaging.notification;

import org.example.infrastructure.messaging.notification.dto.TaskEvent;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class TaskCompletedListener {
    private final NotificationSender notificationSender;

    public TaskCompletedListener(NotificationSender notificationSender) {
        this.notificationSender = notificationSender;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onTaskCompleted(TaskEvent event) {
        notificationSender.send(event.recipient(),
                "Task " + event.taskId() + " has been completed");

    }

}
