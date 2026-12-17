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
    public static RowMapper<BookingView> rowMapper(
        java.util.function.IntFunction<String> labelFn,
        java.util.function.IntFunction<String> posFn
    ) {
        return (rs, rowNum) -> {
            OffsetDateTime depart = rs.getObject("depart_at", OffsetDateTime.class);
            OffsetDateTime checkedIn = rs.getObject("checked_in_at", OffsetDateTime.class);
            OffsetDateTime created = rs.getObject("created_at", OffsetDateTime.class);
            OffsetDateTime cancelled = rs.getObject("cancelled_at", OffsetDateTime.class);
            int seatNum = rs.getInt("seat");
            return new BookingView(
                rs.getLong("id"),
                rs.getLong("trip_id"),
                rs.getString("trip_name"),
                rs.getString("origin"),
                rs.getString("destination"),
                depart != null ? depart.toInstant() : null,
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
