package org.example.domain.state;

import org.example.domain.TaskStatus;

public interface TaskState {
    TaskStatus start(); // Начать выполнение задачи
    TaskStatus pause();	// Приостановить выполнение
    TaskStatus resume(); //	Возобновить выполнение
    TaskStatus complete(); // Завершить задачу
    TaskStatus cancel(); //	Отменить задачу
    TaskStatus reopen(); //	Открыть задачу повторно
}
