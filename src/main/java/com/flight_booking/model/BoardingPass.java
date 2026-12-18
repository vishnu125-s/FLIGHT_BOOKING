package com.flight_booking.model;

import java.time.Instant;
import java.time.OffsetDateTime;
import org.springframework.jdbc.core.RowMapper;

public record BoardingPass(
    long id,
    long bookingId,
    String token,
    BoardingPassStatus status,
    Instant issuedAt,
    Instant boardedAt,
    String boardedBy
) {
    public static final RowMapper<BoardingPass> ROW_MAPPER = (rs, rowNum) -> {
        OffsetDateTime issued = rs.getObject("issued_at", OffsetDateTime.class);
        OffsetDateTime boarded = rs.getObject("boarded_at", OffsetDateTime.class);
        return new BoardingPass(
            rs.getLong("id"),
            rs.getLong("booking_id"),
            rs.getString("token"),
            BoardingPassStatus.valueOf(rs.getString("status")),
            issued != null ? issued.toInstant() : null,
            boarded != null ? boarded.toInstant() : null,
            rs.getString("boarded_by")
        );
    };
}
