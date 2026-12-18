package ru.korolenko.tasks;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.ZoneOffset;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import ru.korolenko.tasks.model.TaskPriority;
import ru.korolenko.tasks.model.TaskStatus;
import ru.korolenko.tasks.model.entity.Task;
import ru.korolenko.tasks.repository.TaskRepository;

@SpringBootTest
class TaskPersistenceIT extends AbstractPostgresIT {

    @Autowired
    private TaskRepository repository;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void clean() {
        jdbc.update("delete from task");
    }

    @Test
    void databaseAssignsUuidEnumsAndEqualUtcTimestamps() {
        Task task = new Task();
        task.setTitle("Подготовить отчёт");
        task.setStatus(TaskStatus.NEW);
        task.setPriority(TaskPriority.HIGH);

        Task saved = repository.saveAndFlush(task);

        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getStatus()).isEqualTo(TaskStatus.NEW);
        assertThat(saved.getPriority()).isEqualTo(TaskPriority.HIGH);
        assertThat(saved.getCreatedAt()).isEqualTo(saved.getUpdatedAt());
        assertThat(saved.getCreatedAt().getOffset()).isEqualTo(ZoneOffset.UTC);
        assertThat(saved.getUpdatedAt().getOffset()).isEqualTo(ZoneOffset.UTC);

        Map<String, Object> row = jdbc.queryForMap(
                "select id, status::text as status, priority::text as priority from task where id = ?",
                saved.getId()
        );
        assertThat(row.get("id")).isEqualTo(saved.getId());
        assertThat(row.get("status")).isEqualTo("NEW");
        assertThat(row.get("priority")).isEqualTo("HIGH");
    }
}
