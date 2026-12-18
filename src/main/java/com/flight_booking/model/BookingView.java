package com.flight_booking.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.OffsetDateTime;
import org.springframework.jdbc.core.RowMapper;

public record BookingView(
    long id,
    long tripId,
    String tripName,
    String origin,
    String destination,
    Instant departAt,
    TripStatus tripStatus,
    Instant revisedDepartAt,
    String statusNote,
    String passenger,
    String phone,
    int seat,
    String seatLabel,
    String seatPosition,
    BookingStatus status,
    BigDecimal amount,
    String reference,
    Instant checkedInAt,
    Instant createdAt,
    Instant cancelledAt
) {
    public Instant effectiveDepartAt() {
        return revisedDepartAt != null ? revisedDepartAt : departAt;
    }

    public static RowMapper<BookingView> rowMapper(
        java.util.function.IntFunction<String> labelFn,
        java.util.function.IntFunction<String> posFn
    ) {
        return (rs, rowNum) -> {
            OffsetDateTime depart = rs.getObject("depart_at", OffsetDateTime.class);
            OffsetDateTime revDepart = rs.getObject("revised_depart_at", OffsetDateTime.class);
            OffsetDateTime checkedIn = rs.getObject("checked_in_at", OffsetDateTime.class);
            OffsetDateTime created = rs.getObject("created_at", OffsetDateTime.class);
            OffsetDateTime cancelled = rs.getObject("cancelled_at", OffsetDateTime.class);
            String tripStatusStr = rs.getString("trip_status");
            int seatNum = rs.getInt("seat");
            return new BookingView(
                rs.getLong("id"),
                rs.getLong("trip_id"),
                rs.getString("trip_name"),
                rs.getString("origin"),
                rs.getString("destination"),
                depart != null ? depart.toInstant() : null,
                tripStatusStr != null ? TripStatus.valueOf(tripStatusStr) : TripStatus.ON_TIME,
                revDepart != null ? revDepart.toInstant() : null,
                rs.getString("status_note"),
                rs.getString("passenger"),
                rs.getString("phone"),
                seatNum,
                labelFn.apply(seatNum),
                posFn.apply(seatNum),
                BookingStatus.valueOf(rs.getString("status")),
                rs.getBigDecimal("amount"),
                rs.getString("reference"),
                checkedIn != null ? checkedIn.toInstant() : null,
                created != null ? created.toInstant() : null,
                cancelled != null ? cancelled.toInstant() : null
            );
        };
    }
}
