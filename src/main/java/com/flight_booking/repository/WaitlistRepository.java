package com.flight_booking.repository;

import com.flight_booking.model.WaitlistEntry;
import com.flight_booking.model.WaitlistStatus;
import java.sql.PreparedStatement;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

@Repository
public class WaitlistRepository {

    private static final String BASE_SELECT = """
        SELECT id, trip_id, user_id, passenger_name, phone, status, active,
               offer_expires_at, booking_id, created_at, resolved_at
        FROM waitlist
        """;

    private final JdbcTemplate jdbcTemplate;

    public WaitlistRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public long insertWaiting(long tripId, long userId, String passengerName, String phone, Instant createdAt) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        OffsetDateTime createdOdt = OffsetDateTime.ofInstant(createdAt, ZoneOffset.UTC);
        try {
            jdbcTemplate.update(con -> {
                PreparedStatement ps = con.prepareStatement(
                    """
                    INSERT INTO waitlist (trip_id, user_id, passenger_name, phone, status, active, created_at)
                    VALUES (?, ?, ?, ?, 'WAITING', 1, ?)
                    """,
                    new String[] { "id" }
                );
                ps.setLong(1, tripId);
                ps.setLong(2, userId);
                ps.setString(3, passengerName);
                ps.setString(4, phone);
                ps.setObject(5, createdOdt);
                return ps;
            }, keyHolder);
            return keyHolder.getKey().longValue();
        } catch (DuplicateKeyException ex) {
            throw new IllegalArgumentException("You are already on the waiting list for this flight.", ex);
        }
    }

    public Optional<WaitlistEntry> findByIdAndUserId(long id, long userId) {
        List<WaitlistEntry> list = jdbcTemplate.query(
            BASE_SELECT + " WHERE id = ? AND user_id = ?",
            WaitlistEntry.ROW_MAPPER,
            id, userId
        );
        return list.stream().findFirst();
    }

    public List<WaitlistEntry> findByUserId(long userId) {
        return jdbcTemplate.query(
            BASE_SELECT + " WHERE user_id = ? ORDER BY created_at DESC, id DESC",
            WaitlistEntry.ROW_MAPPER,
            userId
        );
    }

    public List<WaitlistEntry> findByTripId(long tripId) {
        return jdbcTemplate.query(
            BASE_SELECT + " WHERE trip_id = ? ORDER BY id ASC",
            WaitlistEntry.ROW_MAPPER,
            tripId
        );
    }

    public List<WaitlistEntry> findWaitingForTrip(long tripId) {
        return jdbcTemplate.query(
            BASE_SELECT + " WHERE trip_id = ? AND status = 'WAITING' ORDER BY id ASC",
            WaitlistEntry.ROW_MAPPER,
            tripId
        );
    }

    public List<WaitlistEntry> findExpiredOffers(Instant now) {
        return jdbcTemplate.query(
            BASE_SELECT + " WHERE status = 'OFFERED' AND offer_expires_at <= ? ORDER BY id ASC",
            WaitlistEntry.ROW_MAPPER,
            OffsetDateTime.ofInstant(now, ZoneOffset.UTC)
        );
    }

    public int countOfferedForTrip(long tripId) {
        Integer count = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM waitlist WHERE trip_id = ? AND status = 'OFFERED'",
            Integer.class,
            tripId
        );
        return count != null ? count : 0;
    }

    public int computePosition(long tripId, long entryId) {
        Integer pos = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM waitlist WHERE trip_id = ? AND status = 'WAITING' AND id <= ?",
            Integer.class,
            tripId, entryId
        );
        return pos != null ? pos : 0;
    }

    public void markOffered(long id, Instant expiresAt) {
        jdbcTemplate.update(
            "UPDATE waitlist SET status = 'OFFERED', active = 1, offer_expires_at = ? WHERE id = ? AND status = 'WAITING'",
            OffsetDateTime.ofInstant(expiresAt, ZoneOffset.UTC),
            id
        );
    }

    public void updateOfferExpiry(long id, Instant expiresAt) {
        jdbcTemplate.update(
            "UPDATE waitlist SET offer_expires_at = ? WHERE id = ?",
            OffsetDateTime.ofInstant(expiresAt, ZoneOffset.UTC),
            id
        );
    }

    public void markResolved(long id, WaitlistStatus status, Long bookingId, Instant resolvedAt) {
        jdbcTemplate.update(
            "UPDATE waitlist SET status = ?, active = NULL, booking_id = ?, resolved_at = ? WHERE id = ?",
            status.name(),
            bookingId,
            OffsetDateTime.ofInstant(resolvedAt, ZoneOffset.UTC),
            id
        );
    }

    public void cancelAllActiveForTrip(long tripId, Instant resolvedAt) {
        jdbcTemplate.update(
            "UPDATE waitlist SET status = 'CANCELLED', active = NULL, resolved_at = ? WHERE trip_id = ? AND status IN ('WAITING', 'OFFERED')",
            OffsetDateTime.ofInstant(resolvedAt, ZoneOffset.UTC),
            tripId
        );
    }
}
