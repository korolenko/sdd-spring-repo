package ru.korolenko.tasks.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ru.korolenko.tasks.dto.TaskPageResponse;
import ru.korolenko.tasks.dto.TaskResponse;
import ru.korolenko.tasks.dto.TaskWriteRequest;
import ru.korolenko.tasks.service.TaskService;

@RestController
@RequestMapping("/api/v1/tasks")
@Tag(name = "tasks", description = "Управление задачами")
public class TaskController {

    private final TaskService service;

    public TaskController(TaskService service) {
        this.service = service;
    }

    @PostMapping
    @Operation(summary = "Создать задачу", responses = {
            @ApiResponse(responseCode = "201", description = "Задача создана"),
            @ApiResponse(responseCode = "400", description = "Некорректный запрос")
    })
    public ResponseEntity<TaskResponse> create(@Valid @RequestBody TaskWriteRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request));
    }

    @GetMapping
    @Operation(summary = "Список задач", responses = {
            @ApiResponse(responseCode = "200", description = "Страница задач"),
            @ApiResponse(responseCode = "400", description = "Некорректный запрос")
    })
    public TaskPageResponse list(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String priority,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String dueDateBefore,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            HttpServletRequest request
    ) {
        String[] sortValues = request.getParameterValues("sort");
        List<String> sort = sortValues == null ? List.of() : Arrays.asList(sortValues);
        return service.list(
                TaskQueryParser.status(status),
                TaskQueryParser.priority(priority),
                search,
                TaskQueryParser.dueDateBefore(dueDateBefore),
                TaskPageRequestParser.parse(page, size, sort)
        );
    }

    @GetMapping("/{id}")
    @Operation(summary = "Получить задачу", responses = {
            @ApiResponse(responseCode = "200", description = "Задача найдена"),
            @ApiResponse(responseCode = "400", description = "Некорректный запрос"),
            @ApiResponse(responseCode = "404", description = "Задача не найдена")
    })
    public TaskResponse get(@PathVariable UUID id) {
        return service.get(id);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Полностью заменить задачу", responses = {
            @ApiResponse(responseCode = "200", description = "Задача заменена"),
            @ApiResponse(responseCode = "400", description = "Некорректный запрос"),
            @ApiResponse(responseCode = "404", description = "Задача не найдена")
    })
    public TaskResponse replace(@PathVariable UUID id, @Valid @RequestBody TaskWriteRequest request) {
        return service.replace(id, request);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Удалить задачу", responses = {
            @ApiResponse(responseCode = "204", description = "Задача удалена"),
            @ApiResponse(responseCode = "400", description = "Некорректный запрос"),
            @ApiResponse(responseCode = "404", description = "Задача не найдена")
    })
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
