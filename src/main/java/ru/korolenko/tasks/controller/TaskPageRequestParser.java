package ru.korolenko.tasks.controller;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import ru.korolenko.tasks.exception.BadRequestException;

public final class TaskPageRequestParser {

    static final int DEFAULT_PAGE = 0;
    static final int DEFAULT_SIZE = 20;
    static final int MAX_SIZE = 100;

    private static final Set<String> FIELDS = Set.of(
            "id", "title", "status", "priority", "dueDate", "createdAt", "updatedAt"
    );

    private TaskPageRequestParser() {
    }

    public static Pageable parse(Integer page, Integer size, List<String> sort) {
        int pageNumber = page == null ? DEFAULT_PAGE : page;
        int pageSize = size == null ? DEFAULT_SIZE : size;
        if (pageNumber < 0 || pageSize < 1 || pageSize > MAX_SIZE) {
            throw new BadRequestException("Недопустимая пагинация");
        }
        List<Sort.Order> orders = new ArrayList<>();
        if (sort == null || sort.isEmpty()) {
            orders.add(Sort.Order.desc("createdAt"));
        } else {
            for (String raw : sort) {
                orders.add(parseOrder(raw));
            }
        }
        return PageRequest.of(pageNumber, pageSize, Sort.by(orders));
    }

    private static Sort.Order parseOrder(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new BadRequestException("Недопустимая сортировка");
        }
        String[] parts = raw.split(",", -1);
        if (parts.length != 2) {
            throw new BadRequestException("Недопустимая сортировка");
        }
        String field = parts[0].trim();
        String direction = parts[1].trim();
        if (!FIELDS.contains(field) || (!"asc".equals(direction) && !"desc".equals(direction))) {
            throw new BadRequestException("Недопустимая сортировка");
        }
        return "asc".equals(direction) ? Sort.Order.asc(field) : Sort.Order.desc(field);
    }
}
