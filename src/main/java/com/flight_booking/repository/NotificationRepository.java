package com.flight_booking.repository;

import com.flight_booking.model.Notification;
import com.flight_booking.model.NotificationType;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class NotificationRepository {

    private final JdbcTemplate jdbcTemplate;

    public NotificationRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public boolean insertIdempotent(
        long userId,
        Long bookingId,
        long tripId,
        NotificationType type,
        String title,
        String message,
        Instant oldDepartAt,
        Instant newDepartAt,
        String dedupeKey,
        Instant createdAt
    ) {
        OffsetDateTime oldOdt = oldDepartAt != null ? OffsetDateTime.ofInstant(oldDepartAt, ZoneOffset.UTC) : null;
        OffsetDateTime newOdt = newDepartAt != null ? OffsetDateTime.ofInstant(newDepartAt, ZoneOffset.UTC) : null;
        OffsetDateTime createdOdt = OffsetDateTime.ofInstant(createdAt, ZoneOffset.UTC);
        try {
            jdbcTemplate.update(
                """
                INSERT INTO notifications (user_id, booking_id, trip_id, type, title, message, old_depart_at, new_depart_at, dedupe_key, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                userId, bookingId, tripId, type.name(), title, message, oldOdt, newOdt, dedupeKey, createdOdt
            );
            return true;
        } catch (DuplicateKeyException ex) {
            return false;
        }
    }

    public List<Notification> findByUser(long userId) {
        return jdbcTemplate.query(
            """
            SELECT id, user_id, booking_id, trip_id, type, title, message, old_depart_at, new_depart_at, dedupe_key, created_at, read_at
            FROM notifications
            WHERE user_id = ?
            ORDER BY created_at DESC, id DESC
            """,
            Notification.ROW_MAPPER,
            userId
        );
    }

    public int countUnread(long userId) {
        Integer count = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM notifications WHERE user_id = ? AND read_at IS NULL",
            Integer.class,
            userId
        );
        return count != null ? count : 0;
    }

    public int markRead(long id, long userId, Instant readAt) {
        return jdbcTemplate.update(
            "UPDATE notifications SET read_at = ? WHERE id = ? AND user_id = ? AND read_at IS NULL",
            OffsetDateTime.ofInstant(readAt, ZoneOffset.UTC),
            id,
            userId
        );
    }

    public boolean existsByIdAndUser(long id, long userId) {
        Integer count = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM notifications WHERE id = ? AND user_id = ?",
            Integer.class,
            id, userId
        );
        return count != null && count > 0;
    }

    public int markAllRead(long userId, Instant readAt) {
        return jdbcTemplate.update(
            "UPDATE notifications SET read_at = ? WHERE user_id = ? AND read_at IS NULL",
            OffsetDateTime.ofInstant(readAt, ZoneOffset.UTC),
            userId
        );
    }
}
