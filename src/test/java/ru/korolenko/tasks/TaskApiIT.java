package ru.korolenko.tasks;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import ru.korolenko.tasks.model.TaskPriority;
import ru.korolenko.tasks.model.TaskStatus;
import ru.korolenko.tasks.model.entity.Task;
import ru.korolenko.tasks.repository.TaskRepository;

@SpringBootTest
@AutoConfigureMockMvc
class TaskApiIT extends AbstractPostgresIT {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private TaskRepository repository;

    @BeforeEach
    void clean() {
        jdbc.update("delete from task");
    }

    @Test
    void createsReadsReplacesAndDeletesTask() throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("title", "Подготовить отчёт");
        body.put("description", "текст");
        body.put("status", "NEW");
        body.put("priority", "HIGH");
        body.put("dueDate", "2026-03-01T10:00:00+03:00");

        JsonNode created = create(body);
        assertThat(fieldNames(created)).containsExactlyInAnyOrder(
                "id", "title", "description", "status", "priority", "dueDate", "createdAt", "updatedAt"
        );
        UUID.fromString(created.get("id").asText());
        assertThat(created.get("title").asText()).isEqualTo("Подготовить отчёт");
        assertThat(created.get("description").asText()).isEqualTo("текст");
        assertThat(created.get("status").asText()).isEqualTo("NEW");
        assertThat(created.get("priority").asText()).isEqualTo("HIGH");
        assertThat(created.get("dueDate").asText()).isEqualTo("2026-03-01T07:00:00Z");
        assertThat(created.get("createdAt").asText()).isEqualTo(created.get("updatedAt").asText());
        assertThat(created.get("createdAt").asText()).endsWith("Z");

        JsonNode again = create(Map.of("title", "Подготовить отчёт", "status", "NEW", "priority", "HIGH"));
        assertThat(again.get("id").asText()).isNotEqualTo(created.get("id").asText());

        mockMvc.perform(get("/api/v1/tasks/{id}", created.get("id").asText()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Подготовить отчёт"))
                .andExpect(jsonPath("$.dueDate").value("2026-03-01T07:00:00Z"));

        JsonNode replaced = replaceTask(created.get("id").asText(), Map.of(
                "title", "Новое",
                "description", "другое",
                "status", "IN_PROGRESS",
                "priority", "LOW",
                "dueDate", "2026-04-01T00:00:00Z"
        ));
        assertThat(replaced.get("id").asText()).isEqualTo(created.get("id").asText());
        assertThat(replaced.get("createdAt").asText()).isEqualTo(created.get("createdAt").asText());
        assertThat(replaced.get("title").asText()).isEqualTo("Новое");
        assertThat(replaced.get("status").asText()).isEqualTo("IN_PROGRESS");
        assertThat(replaced.get("priority").asText()).isEqualTo("LOW");
        assertThat(OffsetDateTime.parse(replaced.get("updatedAt").asText()))
                .isAfterOrEqualTo(OffsetDateTime.parse(created.get("updatedAt").asText()));

        JsonNode cleared = replaceTask(created.get("id").asText(), nullableBody("Новое", "IN_PROGRESS", "LOW"));
        assertThat(cleared.get("description").isNull()).isTrue();
        assertThat(cleared.get("dueDate").isNull()).isTrue();

        JsonNode repeated = replaceTask(created.get("id").asText(), nullableBody("Новое", "IN_PROGRESS", "LOW"));
        assertThat(repeated.get("title").asText()).isEqualTo("Новое");
        assertThat(repeated.get("description").isNull()).isTrue();
        assertThat(repeated.get("status").asText()).isEqualTo("IN_PROGRESS");
        assertThat(repeated.get("priority").asText()).isEqualTo("LOW");
        assertThat(repeated.get("dueDate").isNull()).isTrue();

        mockMvc.perform(delete("/api/v1/tasks/{id}", created.get("id").asText()))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));
        mockMvc.perform(get("/api/v1/tasks/{id}", created.get("id").asText()))
                .andExpect(status().isNotFound());
        mockMvc.perform(put("/api/v1/tasks/{id}", created.get("id").asText())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("title", "ещё", "status", "DONE", "priority", "LOW"))))
                .andExpect(status().isNotFound());
    }

    @Test
    void omittedOptionalFieldsAreNull() throws Exception {
        JsonNode created = create(Map.of("title", "Без срока", "status", "DONE", "priority", "MEDIUM"));
        assertThat(created.get("description").isNull()).isTrue();
        assertThat(created.get("dueDate").isNull()).isTrue();
    }

    @Test
    void rejectsInvalidBodiesAndUnknownIds() throws Exception {
        mockMvc.perform(post("/api/v1/tasks").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.path").value("/api/v1/tasks"))
                .andExpect(jsonPath("$.fieldErrors[*].field", containsInAnyOrder("title", "status", "priority")));

        mockMvc.perform(post("/api/v1/tasks").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("title", "   ", "status", "NEW", "priority", "LOW"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[*].field", containsInAnyOrder("title")));

        mockMvc.perform(post("/api/v1/tasks").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("title", "а".repeat(256), "status", "NEW", "priority", "LOW"))))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/v1/tasks").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("title", "Задача", "status", "new", "priority", "LOW"))))
                .andExpect(status().isBadRequest());
        assertThat(jdbc.queryForObject("select count(*) from task", Integer.class)).isZero();

        Map<String, Object> extra = new LinkedHashMap<>();
        extra.put("title", "Задача");
        extra.put("status", "NEW");
        extra.put("priority", "LOW");
        extra.put("id", UUID.randomUUID().toString());
        mockMvc.perform(post("/api/v1/tasks").contentType(MediaType.APPLICATION_JSON).content(json(extra)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors").doesNotExist());

        mockMvc.perform(post("/api/v1/tasks").contentType(MediaType.APPLICATION_JSON).content(""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors").doesNotExist());
        mockMvc.perform(post("/api/v1/tasks").contentType(MediaType.APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors").doesNotExist());

        UUID missing = UUID.randomUUID();
        mockMvc.perform(get("/api/v1/tasks/{id}", missing))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message", containsString(missing.toString())))
                .andExpect(jsonPath("$.fieldErrors").doesNotExist());

        mockMvc.perform(get("/api/v1/tasks/{id}", "not-a-uuid"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors").doesNotExist());

        JsonNode existing = create(Map.of("title", "Оставить", "status", "NEW", "priority", "LOW"));
        Map<String, Object> badReplace = new LinkedHashMap<>();
        badReplace.put("title", "Сломано");
        badReplace.put("status", "DONE");
        badReplace.put("priority", "HIGH");
        badReplace.put("createdAt", "2020-01-01T00:00:00Z");
        mockMvc.perform(put("/api/v1/tasks/{id}", existing.get("id").asText())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(badReplace)))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/tasks/{id}", existing.get("id").asText()))
                .andExpect(jsonPath("$.title").value("Оставить"));

        mockMvc.perform(put("/api/v1/tasks/{id}", "not-a-uuid")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("title", "x", "status", "NEW", "priority", "LOW"))))
                .andExpect(status().isBadRequest());
        mockMvc.perform(delete("/api/v1/tasks/{id}", "not-a-uuid"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/tasks/{id}", existing.get("id").asText()))
                .andExpect(status().isOk());

        mockMvc.perform(delete("/api/v1/tasks/{id}", existing.get("id").asText()))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/v1/tasks/{id}", existing.get("id").asText()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message", containsString(existing.get("id").asText())))
                .andExpect(jsonPath("$.fieldErrors").doesNotExist());

        mockMvc.perform(get("/api/v1/tasks").param("page", "-1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.path").value("/api/v1/tasks"))
                .andExpect(jsonPath("$.fieldErrors").doesNotExist());
        mockMvc.perform(get("/api/v1/tasks").param("size", "0"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/tasks").param("size", "101"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void listsFiltersAndSortsTasks() throws Exception {
        mockMvc.perform(get("/api/v1/tasks"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", empty()))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.totalElements").value(0))
                .andExpect(jsonPath("$.totalPages").value(0));

        for (int i = 0; i < 25; i++) {
            save("task-" + i, TaskStatus.NEW, TaskPriority.LOW, null);
        }
        MvcResult page = mockMvc.perform(get("/api/v1/tasks").param("page", "1").param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(10)))
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.size").value(10))
                .andExpect(jsonPath("$.totalElements").value(25))
                .andExpect(jsonPath("$.totalPages").value(3))
                .andReturn();
        assertThat(fieldNames(objectMapper.readTree(page.getResponse().getContentAsString())))
                .containsExactlyInAnyOrder("content", "page", "size", "totalElements", "totalPages");

        mockMvc.perform(get("/api/v1/tasks"))
                .andExpect(jsonPath("$.content", hasSize(20)))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20));
        mockMvc.perform(get("/api/v1/tasks").param("page", "9").param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", empty()))
                .andExpect(jsonPath("$.totalElements").value(25));

        jdbc.update("delete from task");
        save("c", TaskStatus.NEW, TaskPriority.LOW, null);
        save("a", TaskStatus.NEW, TaskPriority.LOW, null);
        save("b", TaskStatus.NEW, TaskPriority.LOW, null);
        mockMvc.perform(get("/api/v1/tasks").param("sort", "title,asc").param("size", "2").param("page", "0"))
                .andExpect(jsonPath("$.content[0].title").value("a"))
                .andExpect(jsonPath("$.content[1].title").value("b"));
        mockMvc.perform(get("/api/v1/tasks").param("sort", "title,asc").param("size", "2").param("page", "1"))
                .andExpect(jsonPath("$.content[0].title").value("c"));

        jdbc.update("delete from task");
        UUID later = save("позже", TaskStatus.NEW, TaskPriority.LOW, null).getId();
        UUID earlier = save("раньше", TaskStatus.NEW, TaskPriority.LOW, null).getId();
        jdbc.update("update task set created_at = '2026-02-02T00:00:00Z', updated_at = created_at where id = ?", later);
        jdbc.update("update task set created_at = '2026-01-01T00:00:00Z', updated_at = created_at where id = ?", earlier);
        mockMvc.perform(get("/api/v1/tasks").param("size", "2"))
                .andExpect(jsonPath("$.content[0].id").value(later.toString()))
                .andExpect(jsonPath("$.content[1].id").value(earlier.toString()));

        jdbc.update("delete from task");
        save("match", TaskStatus.IN_PROGRESS, TaskPriority.HIGH, null);
        save("other-status", TaskStatus.NEW, TaskPriority.HIGH, null);
        save("other-priority", TaskStatus.IN_PROGRESS, TaskPriority.LOW, null);
        mockMvc.perform(get("/api/v1/tasks").param("status", "IN_PROGRESS").param("priority", "HIGH"))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].title").value("match"));

        jdbc.update("delete from task");
        Task byTitle = save("Alpha Report", TaskStatus.NEW, TaskPriority.LOW, null);
        byTitle.setDescription("ничего");
        repository.saveAndFlush(byTitle);
        Task byDescription = save("заметка", TaskStatus.NEW, TaskPriority.LOW, null);
        byDescription.setDescription("alpha notes");
        repository.saveAndFlush(byDescription);
        save("мимо", TaskStatus.NEW, TaskPriority.LOW, null);
        mockMvc.perform(get("/api/v1/tasks").param("search", "ALPHA").param("size", "10"))
                .andExpect(jsonPath("$.totalElements").value(2));
        mockMvc.perform(get("/api/v1/tasks").param("search", "   "))
                .andExpect(jsonPath("$.totalElements").value(3));

        jdbc.update("delete from task");
        save("100%", TaskStatus.NEW, TaskPriority.LOW, null);
        save("100", TaskStatus.NEW, TaskPriority.LOW, null);
        mockMvc.perform(get("/api/v1/tasks").param("search", "%"))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].title").value("100%"));

        jdbc.update("delete from task");
        save("early", TaskStatus.NEW, TaskPriority.LOW, OffsetDateTime.parse("2026-01-31T23:00:00Z"));
        save("boundary", TaskStatus.NEW, TaskPriority.LOW, OffsetDateTime.parse("2026-02-01T00:00:00Z"));
        save("none", TaskStatus.NEW, TaskPriority.LOW, null);
        mockMvc.perform(get("/api/v1/tasks").param("dueDateBefore", "2026-02-01"))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].title").value("early"));

        mockMvc.perform(get("/api/v1/tasks").param("status", "new"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors").doesNotExist());
        mockMvc.perform(get("/api/v1/tasks").param("dueDateBefore", "2026-02-31"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/tasks").param("sort", "unknown,asc"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/tasks").param("sort", "title,UP"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void exposesOpenApiAndSwaggerUi() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/v1/tasks']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/tasks/{id}']").exists());
        mockMvc.perform(get("/swagger-ui/index.html"))
                .andExpect(status().isOk());
    }

    private JsonNode create(Map<String, ?> body) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(body)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private JsonNode replaceTask(String id, Map<String, ?> body) throws Exception {
        MvcResult result = mockMvc.perform(put("/api/v1/tasks/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(body)))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private Map<String, Object> nullableBody(String title, String status, String priority) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("title", title);
        body.put("description", null);
        body.put("status", status);
        body.put("priority", priority);
        body.put("dueDate", null);
        return body;
    }

    private String json(Map<String, ?> body) throws Exception {
        return objectMapper.writeValueAsString(body);
    }

    private Task save(String title, TaskStatus status, TaskPriority priority, OffsetDateTime dueDate) {
        Task task = new Task();
        task.setTitle(title);
        task.setStatus(status);
        task.setPriority(priority);
        task.setDueDate(dueDate);
        return repository.saveAndFlush(task);
    }

    private static List<String> fieldNames(JsonNode node) {
        List<String> names = new ArrayList<>();
        node.fieldNames().forEachRemaining(names::add);
        return names;
    }
}
