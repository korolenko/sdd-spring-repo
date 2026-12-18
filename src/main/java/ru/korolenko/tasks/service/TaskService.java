package ru.korolenko.tasks.service;

import java.time.LocalDate;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.korolenko.tasks.config.UtcDateTimeProvider;
import ru.korolenko.tasks.dto.TaskPageResponse;
import ru.korolenko.tasks.dto.TaskResponse;
import ru.korolenko.tasks.dto.TaskWriteRequest;
import ru.korolenko.tasks.exception.TaskNotFoundException;
import ru.korolenko.tasks.model.TaskPriority;
import ru.korolenko.tasks.model.TaskStatus;
import ru.korolenko.tasks.model.entity.Task;
import ru.korolenko.tasks.repository.TaskRepository;
import ru.korolenko.tasks.repository.TaskSpecifications;

@Service
@Transactional
public class TaskService {

    private final TaskRepository repository;
    private final UtcDateTimeProvider clock;

    public TaskService(TaskRepository repository, UtcDateTimeProvider clock) {
        this.repository = repository;
        this.clock = clock;
    }

    public TaskResponse create(TaskWriteRequest request) {
        clock.pin();
        try {
            Task task = new Task();
            TaskMapper.apply(task, request);
            return TaskMapper.toResponse(repository.saveAndFlush(task));
        } finally {
            clock.unpin();
        }
    }

    @Transactional(readOnly = true)
    public TaskResponse get(UUID id) {
        return TaskMapper.toResponse(find(id));
    }

    public TaskResponse replace(UUID id, TaskWriteRequest request) {
        Task task = find(id);
        TaskMapper.apply(task, request);
        return TaskMapper.toResponse(repository.saveAndFlush(task));
    }

    public void delete(UUID id) {
        if (!repository.existsById(id)) {
            throw new TaskNotFoundException(id);
        }
        repository.deleteById(id);
    }

    @Transactional(readOnly = true)
    public TaskPageResponse list(
            TaskStatus status,
            TaskPriority priority,
            String search,
            LocalDate dueDateBefore,
            Pageable pageable
    ) {
        Page<Task> page = repository.findAll(
                TaskSpecifications.filter(status, priority, search, dueDateBefore),
                pageable
        );
        return new TaskPageResponse(
                page.getContent().stream().map(TaskMapper::toResponse).toList(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages()
        );
    }

    private Task find(UUID id) {
        return repository.findById(id).orElseThrow(() -> new TaskNotFoundException(id));
    }
}
