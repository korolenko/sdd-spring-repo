package ru.korolenko.tasks;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import ru.korolenko.tasks.model.TaskPriority;
import ru.korolenko.tasks.model.TaskStatus;
import ru.korolenko.tasks.model.entity.Task;
import ru.korolenko.tasks.repository.TaskRepository;
import ru.korolenko.tasks.repository.TaskSpecifications;

@SpringBootTest
class TaskFilterIT extends AbstractPostgresIT {

    @Autowired
    private TaskRepository repository;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void clean() {
        jdbc.update("delete from task");
    }

    @Test
    void filtersSearchAndDueDateOnPostgres() {
        save("100%", null, TaskStatus.NEW, TaskPriority.LOW);
        save("plain", null, TaskStatus.NEW, TaskPriority.LOW);
        save("early", OffsetDateTime.parse("2026-01-31T23:00:00Z"), TaskStatus.NEW, TaskPriority.LOW);
        save("boundary", OffsetDateTime.parse("2026-02-01T00:00:00Z"), TaskStatus.NEW, TaskPriority.LOW);
        save("none", null, TaskStatus.DONE, TaskPriority.HIGH);

        assertThat(titles(null, null, "%", null)).containsExactly("100%");
        assertThat(titles(null, null, "   ", null))
                .containsExactlyInAnyOrder("100%", "plain", "early", "boundary", "none");
        assertThat(titles(null, null, null, LocalDate.parse("2026-02-01"))).containsExactly("early");
        assertThat(titles(TaskStatus.DONE, TaskPriority.HIGH, null, null)).containsExactly("none");
    }

    private void save(String title, OffsetDateTime dueDate, TaskStatus status, TaskPriority priority) {
        Task task = new Task();
        task.setTitle(title);
        task.setDueDate(dueDate);
        task.setStatus(status);
        task.setPriority(priority);
        repository.saveAndFlush(task);
    }

    private List<String> titles(TaskStatus status, TaskPriority priority, String search, LocalDate dueDateBefore) {
        return repository.findAll(TaskSpecifications.filter(status, priority, search, dueDateBefore)).stream()
                .map(Task::getTitle)
                .toList();
    }
}
