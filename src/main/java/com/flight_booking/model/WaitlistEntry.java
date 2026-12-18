package com.flight_booking.model;

import java.time.Instant;
import java.time.OffsetDateTime;
import org.springframework.jdbc.core.RowMapper;

public record WaitlistEntry(
    long id,
    long tripId,
    long userId,
    String passengerName,
    String phone,
    WaitlistStatus status,
    Integer active,
    Instant offerExpiresAt,
    Long bookingId,
    Instant createdAt,
    Instant resolvedAt
) {
    public static final RowMapper<WaitlistEntry> ROW_MAPPER = (rs, rowNum) -> {
        int rawActive = rs.getInt("active");
        Integer active = rs.wasNull() ? null : rawActive;
        long rawBookingId = rs.getLong("booking_id");
        Long bookingId = rs.wasNull() ? null : rawBookingId;
        OffsetDateTime expires = rs.getObject("offer_expires_at", OffsetDateTime.class);
        OffsetDateTime created = rs.getObject("created_at", OffsetDateTime.class);
        OffsetDateTime resolved = rs.getObject("resolved_at", OffsetDateTime.class);
        return new WaitlistEntry(
            rs.getLong("id"),
            rs.getLong("trip_id"),
            rs.getLong("user_id"),
            rs.getString("passenger_name"),
            rs.getString("phone"),
            WaitlistStatus.valueOf(rs.getString("status")),
            active,
            expires != null ? expires.toInstant() : null,
            bookingId,
            created != null ? created.toInstant() : null,
            resolved != null ? resolved.toInstant() : null
        );
    };
}
