package com.flight_booking.model;

import java.time.Instant;
import java.time.OffsetDateTime;
import org.springframework.jdbc.core.RowMapper;

public record Notification(
    long id,
    long userId,
    Long bookingId,
    long tripId,
    NotificationType type,
    String title,
    String message,
    Instant oldDepartAt,
    Instant newDepartAt,
    String dedupeKey,
    Instant createdAt,
    Instant readAt
) {
    public boolean isUnread() {
        return readAt == null;
    }

    public static final RowMapper<Notification> ROW_MAPPER = (rs, rowNum) -> {
        long rawBookingId = rs.getLong("booking_id");
        Long bookingId = rs.wasNull() ? null : rawBookingId;
        OffsetDateTime oldDep = rs.getObject("old_depart_at", OffsetDateTime.class);
        OffsetDateTime newDep = rs.getObject("new_depart_at", OffsetDateTime.class);
        OffsetDateTime created = rs.getObject("created_at", OffsetDateTime.class);
        OffsetDateTime read = rs.getObject("read_at", OffsetDateTime.class);
        return new Notification(
            rs.getLong("id"),
            rs.getLong("user_id"),
            bookingId,
            rs.getLong("trip_id"),
            NotificationType.valueOf(rs.getString("type")),
            rs.getString("title"),
            rs.getString("message"),
            oldDep != null ? oldDep.toInstant() : null,
            newDep != null ? newDep.toInstant() : null,
            rs.getString("dedupe_key"),
            created != null ? created.toInstant() : null,
            read != null ? read.toInstant() : null
        );
    };
}
