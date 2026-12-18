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
    BigDecimal fare,
    TripStatus status,
    Instant revisedDepartAt,
    String statusNote,
    Instant statusUpdatedAt
) {
    public Instant effectiveDeparture() {
        return revisedDepartAt != null ? revisedDepartAt : departAt;
    }

    public boolean isDeparted(Instant now) {
        Instant effective = effectiveDeparture();
        return effective == null || !effective.isAfter(now);
    }

    public boolean isDelayed() {
        return status == TripStatus.DELAYED && revisedDepartAt != null;
    }

    public boolean isCancelled() {
        return status == TripStatus.CANCELLED;
    }

    public static final RowMapper<Trip> ROW_MAPPER = (rs, rowNum) -> {
        OffsetDateTime odt = rs.getObject("depart_at", OffsetDateTime.class);
        OffsetDateTime rev = rs.getObject("revised_depart_at", OffsetDateTime.class);
        OffsetDateTime upd = rs.getObject("status_updated_at", OffsetDateTime.class);
        String statusStr = rs.getString("status");
        return new Trip(
            rs.getLong("id"),
            rs.getString("name"),
            rs.getString("origin"),
            rs.getString("destination"),
            odt != null ? odt.toInstant() : null,
            rs.getInt("capacity"),
            rs.getBigDecimal("fare"),
            statusStr != null ? TripStatus.valueOf(statusStr) : TripStatus.ON_TIME,
            rev != null ? rev.toInstant() : null,
            rs.getString("status_note"),
            upd != null ? upd.toInstant() : null
        );
    };
}
