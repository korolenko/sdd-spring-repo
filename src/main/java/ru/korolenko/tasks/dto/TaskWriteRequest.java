package ru.korolenko.tasks.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.OffsetDateTime;
import ru.korolenko.tasks.model.TaskPriority;
import ru.korolenko.tasks.model.TaskStatus;

public record TaskWriteRequest(
        @NotBlank(message = "Название обязательно")
        @Size(max = 255, message = "Название длиннее 255 символов")
        String title,
        String description,
        @NotNull(message = "Статус обязателен")
        TaskStatus status,
        @NotNull(message = "Приоритет обязателен")
        TaskPriority priority,
        OffsetDateTime dueDate
) {
}
