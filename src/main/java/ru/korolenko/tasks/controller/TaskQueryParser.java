package ru.korolenko.tasks.controller;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import ru.korolenko.tasks.exception.BadRequestException;
import ru.korolenko.tasks.model.TaskPriority;
import ru.korolenko.tasks.model.TaskStatus;

public final class TaskQueryParser {

    private TaskQueryParser() {
    }

    public static TaskStatus status(String raw) {
        if (raw == null) {
            return null;
        }
        if (raw.isBlank()) {
            throw new BadRequestException("Недопустимый status");
        }
        try {
            return TaskStatus.valueOf(raw);
        } catch (IllegalArgumentException exception) {
            throw new BadRequestException("Недопустимый status");
        }
    }

    public static TaskPriority priority(String raw) {
        if (raw == null) {
            return null;
        }
        if (raw.isBlank()) {
            throw new BadRequestException("Недопустимый priority");
        }
        try {
            return TaskPriority.valueOf(raw);
        } catch (IllegalArgumentException exception) {
            throw new BadRequestException("Недопустимый priority");
        }
    }

    public static LocalDate dueDateBefore(String raw) {
        if (raw == null) {
            return null;
        }
        if (raw.isBlank()) {
            throw new BadRequestException("Недопустимый dueDateBefore");
        }
        try {
            return LocalDate.parse(raw);
        } catch (DateTimeParseException exception) {
            throw new BadRequestException("Недопустимый dueDateBefore");
        }
    }
}
