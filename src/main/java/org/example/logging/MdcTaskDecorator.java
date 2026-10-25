package org.example.logging;

import org.slf4j.MDC;
import org.springframework.core.task.TaskDecorator;

import java.util.Map;

public class MdcTaskDecorator implements TaskDecorator {

    @Override
    public Runnable decorate(Runnable runnable) {

        // 1. Копируем MDC вызывающего потока
        Map<String, String> capturedContext =
                MDC.getCopyOfContextMap();

        return () -> {

            // 2. Сохраняем MDC рабочего потока
            Map<String, String> previousContext =
                    MDC.getCopyOfContextMap();

            try {
                // 3. Устанавливаем контекст вызывающего потока
                if (capturedContext != null) {
                    MDC.setContextMap(capturedContext);
                } else {
                    MDC.clear();
                }

                // 4. Выполняем асинхронную задачу
                runnable.run();

            } finally {
                // 5. Восстанавливаем прежний контекст
                if (previousContext != null) {
                    MDC.setContextMap(previousContext);
                } else {
                    MDC.clear();
                }
            }
        };
    }
}