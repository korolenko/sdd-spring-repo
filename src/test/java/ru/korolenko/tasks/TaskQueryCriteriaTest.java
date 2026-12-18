package ru.korolenko.tasks;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.Test;
import ru.korolenko.tasks.repository.TaskSpecifications;

class TaskQueryCriteriaTest {

    @Test
    void escapesLikeWildcardsAndBuildsUtcCutoff() {
        assertThat(TaskSpecifications.escapeLike("100%")).isEqualTo("100\\%");
        assertThat(TaskSpecifications.escapeLike("a_b")).isEqualTo("a\\_b");
        assertThat(TaskSpecifications.escapeLike("a\\b")).isEqualTo("a\\\\b");
        assertThat(TaskSpecifications.dueDateCutoff(LocalDate.of(2026, 2, 1)))
                .isEqualTo(OffsetDateTime.parse("2026-02-01T00:00:00Z"));
    }
}
