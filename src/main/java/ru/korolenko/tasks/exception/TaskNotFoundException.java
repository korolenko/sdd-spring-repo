package ru.korolenko.tasks.exception;

import java.util.UUID;

public class TaskNotFoundException extends RuntimeException {

    public TaskNotFoundException(UUID id) {
        super("Задача не найдена: " + id);
    }
}
