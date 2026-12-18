package com.flight_booking.repository;

import com.flight_booking.model.Trip;
import com.flight_booking.model.TripStatus;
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

    private static final String BASE_SELECT = """
        SELECT id, name, origin, destination, depart_at, capacity, fare,
               status, revised_depart_at, status_note, status_updated_at
        FROM trips
        """;

    private final JdbcTemplate jdbcTemplate;

    public TripRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<Trip> findAll(String query) {
        if (query == null || query.isBlank()) {
            return jdbcTemplate.query(
                BASE_SELECT + " ORDER BY COALESCE(revised_depart_at, depart_at) ASC, id ASC",
                Trip.ROW_MAPPER
            );
        }
        String pattern = "%" + query.trim().toLowerCase() + "%";
        return jdbcTemplate.query(
            BASE_SELECT + """
            WHERE LOWER(name) LIKE ? OR LOWER(origin) LIKE ? OR LOWER(destination) LIKE ?
            ORDER BY COALESCE(revised_depart_at, depart_at) ASC, id ASC
            """,
            Trip.ROW_MAPPER,
            pattern, pattern, pattern
        );
    }

    public List<Trip> findUpcoming(String query, Instant now) {
        OffsetDateTime nowOdt = OffsetDateTime.ofInstant(now, ZoneOffset.UTC);
        if (query == null || query.isBlank()) {
            return jdbcTemplate.query(
                BASE_SELECT + """
                WHERE COALESCE(revised_depart_at, depart_at) > ? AND status <> 'CANCELLED'
                ORDER BY COALESCE(revised_depart_at, depart_at) ASC, id ASC
                """,
                Trip.ROW_MAPPER,
                nowOdt
            );
        }
        String pattern = "%" + query.trim().toLowerCase() + "%";
        return jdbcTemplate.query(
            BASE_SELECT + """
            WHERE COALESCE(revised_depart_at, depart_at) > ? AND status <> 'CANCELLED'
              AND (LOWER(name) LIKE ? OR LOWER(origin) LIKE ? OR LOWER(destination) LIKE ?)
            ORDER BY COALESCE(revised_depart_at, depart_at) ASC, id ASC
            """,
            Trip.ROW_MAPPER,
            nowOdt, pattern, pattern, pattern
        );
    }

    public Optional<Trip> findById(long id) {
        List<Trip> results = jdbcTemplate.query(
            BASE_SELECT + " WHERE id = ?",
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

    public int updateStatus(long id, TripStatus status, Instant revisedDepartAt, String note, Instant updatedAt) {
        OffsetDateTime revOdt = revisedDepartAt != null ? OffsetDateTime.ofInstant(revisedDepartAt, ZoneOffset.UTC) : null;
        OffsetDateTime updOdt = OffsetDateTime.ofInstant(updatedAt, ZoneOffset.UTC);
        return jdbcTemplate.update(
            "UPDATE trips SET status = ?, revised_depart_at = ?, status_note = ?, status_updated_at = ? WHERE id = ?",
            status.name(), revOdt, note, updOdt, id
        );
    }

    public long countTotal() {
        Long count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM trips", Long.class);
        return count != null ? count : 0L;
    }

    public long countUpcoming(Instant now) {
        Long count = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM trips WHERE COALESCE(revised_depart_at, depart_at) > ? AND status <> 'CANCELLED'",
            Long.class,
            OffsetDateTime.ofInstant(now, ZoneOffset.UTC)
        );
        return count != null ? count : 0L;
    }
}
