package com.flight_booking.model;

import java.time.Instant;
import java.time.OffsetDateTime;
import org.springframework.jdbc.core.RowMapper;

public record AppUser(
    long id,
    String username,
    String passwordHash,
    UserRole role,
    String fullName,
    String phone,
    Instant createdAt
) {
    public static final RowMapper<AppUser> ROW_MAPPER = (rs, rowNum) -> {
        OffsetDateTime created = rs.getObject("created_at", OffsetDateTime.class);
        return new AppUser(
            rs.getLong("id"),
            rs.getString("username"),
            rs.getString("password_hash"),
            UserRole.valueOf(rs.getString("role")),
            rs.getString("full_name"),
            rs.getString("phone"),
            created != null ? created.toInstant() : null
        );
    };
}
