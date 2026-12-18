package ru.korolenko.tasks.config;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAccessor;
import java.util.Optional;
import org.springframework.data.auditing.DateTimeProvider;
import org.springframework.stereotype.Component;

@Component("utcDateTimeProvider")
public class UtcDateTimeProvider implements DateTimeProvider {

    private final ThreadLocal<OffsetDateTime> pinned = new ThreadLocal<>();

    public void pin() {
        pinned.set(OffsetDateTime.now(ZoneOffset.UTC));
    }

    public void unpin() {
        pinned.remove();
    }

    @Override
    public Optional<TemporalAccessor> getNow() {
        OffsetDateTime value = pinned.get();
        if (value == null) {
            value = OffsetDateTime.now(ZoneOffset.UTC);
        }
        return Optional.of(value.truncatedTo(ChronoUnit.MICROS));
    }
}
