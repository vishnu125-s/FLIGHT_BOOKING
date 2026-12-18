package com.flight_booking.model;

import java.time.Instant;
import java.time.OffsetDateTime;
import org.springframework.jdbc.core.RowMapper;

public record BoardingScan(
    long id,
    Long tripId,
    String tokenPrefix,
    String result,
    String reason,
    String scannedBy,
    Instant scannedAt
) {
    public static final RowMapper<BoardingScan> ROW_MAPPER = (rs, rowNum) -> {
        long rawTripId = rs.getLong("trip_id");
        Long tripId = rs.wasNull() ? null : rawTripId;
        OffsetDateTime scanned = rs.getObject("scanned_at", OffsetDateTime.class);
        return new BoardingScan(
            rs.getLong("id"),
            tripId,
            rs.getString("token_prefix"),
            rs.getString("result"),
            rs.getString("reason"),
            rs.getString("scanned_by"),
            scanned != null ? scanned.toInstant() : null
        );
    };
}
