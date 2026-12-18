package ru.korolenko.tasks.repository;

import jakarta.persistence.criteria.Predicate;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.data.jpa.domain.Specification;
import ru.korolenko.tasks.model.TaskPriority;
import ru.korolenko.tasks.model.TaskStatus;
import ru.korolenko.tasks.model.entity.Task;

public final class TaskSpecifications {

    private static final char ESCAPE = '\\';

    private TaskSpecifications() {
    }

    public static Specification<Task> filter(
            TaskStatus status,
            TaskPriority priority,
            String search,
            LocalDate dueDateBefore
    ) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (priority != null) {
                predicates.add(cb.equal(root.get("priority"), priority));
            }
            if (search != null && !search.isBlank()) {
                String pattern = "%" + escapeLike(search.trim().toLowerCase(Locale.ROOT)) + "%";
                Predicate title = cb.like(cb.lower(root.get("title")), pattern, ESCAPE);
                Predicate description = cb.like(cb.lower(root.get("description")), pattern, ESCAPE);
                predicates.add(cb.or(title, description));
            }
            if (dueDateBefore != null) {
                predicates.add(cb.lessThan(root.get("dueDate"), dueDateCutoff(dueDateBefore)));
            }
            if (predicates.isEmpty()) {
                return cb.conjunction();
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    public static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    public static OffsetDateTime dueDateCutoff(LocalDate date) {
        return date.atStartOfDay().atOffset(ZoneOffset.UTC);
    }
}
