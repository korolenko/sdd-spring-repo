package ru.korolenko.tasks;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest
class TaskSchemaIT extends AbstractPostgresIT {

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void liquibaseCreatesTaskColumns() {
        List<String> columns = jdbc.queryForList(
                """
                select column_name
                from information_schema.columns
                where table_schema = 'public' and table_name = 'task'
                """,
                String.class
        );

        assertThat(columns).containsExactlyInAnyOrder(
                "id",
                "title",
                "description",
                "status",
                "priority",
                "due_date",
                "created_at",
                "updated_at"
        );
    }
}
