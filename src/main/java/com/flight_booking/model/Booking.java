package com.flight_booking.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.OffsetDateTime;
import org.springframework.jdbc.core.RowMapper;

public record Booking(
    long id,
    long tripId,
    String passenger,
    String phone,
    int seat,
    BookingStatus status,
    BigDecimal amount,
    String reference,
    Instant checkedInAt,
    Instant createdAt,
    Instant cancelledAt,
    Long userId
) {
    public static final RowMapper<Booking> ROW_MAPPER = (rs, rowNum) -> {
        OffsetDateTime checkedIn = rs.getObject("checked_in_at", OffsetDateTime.class);
        OffsetDateTime created = rs.getObject("created_at", OffsetDateTime.class);
        OffsetDateTime cancelled = rs.getObject("cancelled_at", OffsetDateTime.class);
        long rawUserId = rs.getLong("user_id");
        Long userId = rs.wasNull() ? null : rawUserId;
        return new Booking(
            rs.getLong("id"),
            rs.getLong("trip_id"),
            rs.getString("passenger"),
            rs.getString("phone"),
            rs.getInt("seat"),
            BookingStatus.valueOf(rs.getString("status")),
            rs.getBigDecimal("amount"),
            rs.getString("reference"),
            checkedIn != null ? checkedIn.toInstant() : null,
            created != null ? created.toInstant() : null,
            cancelled != null ? cancelled.toInstant() : null,
            userId
        );
    };
}
