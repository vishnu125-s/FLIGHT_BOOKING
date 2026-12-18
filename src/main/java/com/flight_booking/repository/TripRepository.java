package com.flight_booking.repository;

import com.flight_booking.model.Trip;
import java.math.BigDecimal;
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
public class TripRepository {

    private final JdbcTemplate jdbcTemplate;

    public TripRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<Trip> findAll(String query) {
        if (query == null || query.isBlank()) {
            return jdbcTemplate.query(
                "SELECT id, name, origin, destination, depart_at, capacity, fare FROM trips ORDER BY depart_at ASC, id ASC",
                Trip.ROW_MAPPER
            );
        }
        String pattern = "%" + query.trim().toLowerCase() + "%";
        return jdbcTemplate.query(
            """
            SELECT id, name, origin, destination, depart_at, capacity, fare
            FROM trips
            WHERE LOWER(name) LIKE ? OR LOWER(origin) LIKE ? OR LOWER(destination) LIKE ?
            ORDER BY depart_at ASC, id ASC
            """,
            Trip.ROW_MAPPER,
            pattern, pattern, pattern
        );
    }

    public List<Trip> findUpcoming(String query, Instant now) {
        OffsetDateTime nowOdt = OffsetDateTime.ofInstant(now, ZoneOffset.UTC);
        if (query == null || query.isBlank()) {
            return jdbcTemplate.query(
                """
                SELECT id, name, origin, destination, depart_at, capacity, fare
                FROM trips
                WHERE depart_at > ?
                ORDER BY depart_at ASC, id ASC
                """,
                Trip.ROW_MAPPER,
                nowOdt
            );
        }
        String pattern = "%" + query.trim().toLowerCase() + "%";
        return jdbcTemplate.query(
            """
            SELECT id, name, origin, destination, depart_at, capacity, fare
            FROM trips
            WHERE depart_at > ? AND (LOWER(name) LIKE ? OR LOWER(origin) LIKE ? OR LOWER(destination) LIKE ?)
            ORDER BY depart_at ASC, id ASC
            """,
            Trip.ROW_MAPPER,
            nowOdt, pattern, pattern, pattern
        );
    }

    public Optional<Trip> findById(long id) {
        List<Trip> results = jdbcTemplate.query(
            "SELECT id, name, origin, destination, depart_at, capacity, fare FROM trips WHERE id = ?",
            Trip.ROW_MAPPER,
            id
        );
        return results.stream().findFirst();
    }

    public long create(String name, String origin, String destination, Instant departAt, int capacity, BigDecimal fare) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        OffsetDateTime departOdt = OffsetDateTime.ofInstant(departAt, ZoneOffset.UTC);
        jdbcTemplate.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                "INSERT INTO trips (name, origin, destination, depart_at, capacity, fare) VALUES (?, ?, ?, ?, ?, ?)",
                new String[] { "id" }
            );
            ps.setString(1, name);
            ps.setString(2, origin);
            ps.setString(3, destination);
            ps.setObject(4, departOdt);
            ps.setInt(5, capacity);
            ps.setBigDecimal(6, fare);
            return ps;
        }, keyHolder);
        return keyHolder.getKey().longValue();
    }

    public int update(long id, String name, String origin, String destination, Instant departAt, int capacity, BigDecimal fare) {
        OffsetDateTime departOdt = OffsetDateTime.ofInstant(departAt, ZoneOffset.UTC);
        return jdbcTemplate.update(
            "UPDATE trips SET name = ?, origin = ?, destination = ?, depart_at = ?, capacity = ?, fare = ? WHERE id = ?",
            name, origin, destination, departOdt, capacity, fare, id
        );
    }

    public long countTotal() {
        Long count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM trips", Long.class);
        return count != null ? count : 0L;
    }

    public long countUpcoming(Instant now) {
        Long count = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM trips WHERE depart_at > ?",
            Long.class,
            OffsetDateTime.ofInstant(now, ZoneOffset.UTC)
        );
        return count != null ? count : 0L;
    }
}
