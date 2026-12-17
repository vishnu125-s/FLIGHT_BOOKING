package com.flight_booking.repository;

import com.flight_booking.model.AppUser;
import com.flight_booking.model.UserRole;
import java.sql.PreparedStatement;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

@Repository
public class UserRepository {

    private final JdbcTemplate jdbcTemplate;

    public UserRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Optional<AppUser> findByUsername(String username) {
        if (username == null || username.isBlank()) {
            return Optional.empty();
        }
        List<AppUser> users = jdbcTemplate.query(
            """
            SELECT id, username, password_hash, role, full_name, phone, created_at
            FROM users WHERE LOWER(username) = ?
            """,
            AppUser.ROW_MAPPER,
            username.trim().toLowerCase()
        );
        return users.stream().findFirst();
    }

    public Optional<AppUser> findById(long id) {
        List<AppUser> users = jdbcTemplate.query(
            """
            SELECT id, username, password_hash, role, full_name, phone, created_at
            FROM users WHERE id = ?
            """,
            AppUser.ROW_MAPPER,
            id
        );
        return users.stream().findFirst();
    }

    public boolean existsByUsername(String username) {
        if (username == null || username.isBlank()) {
            return false;
        }
        Integer count = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM users WHERE LOWER(username) = ?",
            Integer.class,
            username.trim().toLowerCase()
        );
        return count != null && count > 0;
    }

    public long create(String username, String passwordHash, UserRole role, String fullName, String phone, Instant createdAt) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        OffsetDateTime createdOdt = OffsetDateTime.ofInstant(createdAt, ZoneOffset.UTC);
        jdbcTemplate.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                """
                INSERT INTO users (username, password_hash, role, full_name, phone, created_at)
                VALUES (?, ?, ?, ?, ?, ?)
                """,
                new String[] { "id" }
            );
            ps.setString(1, username.trim().toLowerCase());
            ps.setString(2, passwordHash);
            ps.setString(3, role.name());
            ps.setString(4, fullName.trim());
            ps.setString(5, phone.trim());
            ps.setObject(6, createdOdt);
            return ps;
        }, keyHolder);
        return keyHolder.getKey().longValue();
    }
}
