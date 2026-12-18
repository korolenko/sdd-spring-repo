package ru.korolenko.tasks.service;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import ru.korolenko.tasks.dto.TaskResponse;
import ru.korolenko.tasks.dto.TaskWriteRequest;
import ru.korolenko.tasks.model.entity.Task;

public final class TaskMapper {

    private TaskMapper() {
    }

    public static void apply(Task task, TaskWriteRequest request) {
        task.setTitle(request.title().trim());
        task.setDescription(blankToNull(request.description()));
        task.setStatus(request.status());
        task.setPriority(request.priority());
        task.setDueDate(toUtc(request.dueDate()));
    }

    public static TaskResponse toResponse(Task task) {
        return new TaskResponse(
                task.getId(),
                task.getTitle(),
                task.getDescription(),
                task.getStatus(),
                task.getPriority(),
                toUtc(task.getDueDate()),
                toUtc(task.getCreatedAt()),
                toUtc(task.getUpdatedAt())
        );
    }

    private static String blankToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value;
    }

    private static OffsetDateTime toUtc(OffsetDateTime value) {
        if (value == null) {
            return null;
        }
        return value.withOffsetSameInstant(ZoneOffset.UTC).truncatedTo(ChronoUnit.MICROS);
    }
}
