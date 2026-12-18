package com.flight_booking.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.OffsetDateTime;
import org.springframework.jdbc.core.RowMapper;

public record Trip(
    long id,
    String name,
    String origin,
    String destination,
    Instant departAt,
    int capacity,
    BigDecimal fare
) {
    public boolean isDeparted(Instant now) {
        return departAt == null || !departAt.isAfter(now);
    }

    public static final RowMapper<Trip> ROW_MAPPER = (rs, rowNum) -> {
        OffsetDateTime odt = rs.getObject("depart_at", OffsetDateTime.class);
        return new Trip(
            rs.getLong("id"),
            rs.getString("name"),
            rs.getString("origin"),
            rs.getString("destination"),
            odt != null ? odt.toInstant() : null,
            rs.getInt("capacity"),
            rs.getBigDecimal("fare")
        );
    };
}
