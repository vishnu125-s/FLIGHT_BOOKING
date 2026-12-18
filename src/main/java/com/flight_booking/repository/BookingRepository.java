package com.flight_booking.repository;

import com.flight_booking.model.Booking;
import com.flight_booking.model.BookingStatus;
import com.flight_booking.model.BookingView;
import com.flight_booking.service.BookingRules;
import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

@Repository
public class BookingRepository {

    private static final String VIEW_SELECT = """
        SELECT b.id, b.trip_id, t.name AS trip_name, t.origin, t.destination, t.depart_at,
               t.status AS trip_status, t.revised_depart_at, t.status_note,
               b.passenger, b.phone, b.seat, b.status, b.amount, b.reference,
               b.checked_in_at, b.created_at, b.cancelled_at
        FROM bookings b
        JOIN trips t ON b.trip_id = t.id
        """;

    private static final RowMapper<BookingView> VIEW_MAPPER =
        BookingView.rowMapper(BookingRules::seatLabel, BookingRules::seatPosition);

    private final JdbcTemplate jdbcTemplate;

    public BookingRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<BookingView> findAll(String query, String statusFilter) {
        StringBuilder sql = new StringBuilder(VIEW_SELECT).append(" WHERE 1=1");
        List<Object> params = new ArrayList<>();

        if (query != null && !query.isBlank()) {
            String pattern = "%" + query.trim().toLowerCase() + "%";
            sql.append(" AND (LOWER(b.reference) LIKE ? OR LOWER(b.passenger) LIKE ? OR LOWER(b.phone) LIKE ? OR LOWER(t.name) LIKE ?)");
            params.add(pattern);
            params.add(pattern);
            params.add(pattern);
            params.add(pattern);
        }
        if (statusFilter != null && !statusFilter.isBlank()) {
            sql.append(" AND b.status = ?");
            params.add(statusFilter.trim().toUpperCase());
        }
        sql.append(" ORDER BY b.created_at DESC, b.id DESC");
        return jdbcTemplate.query(sql.toString(), VIEW_MAPPER, params.toArray());
    }

    public List<BookingView> findRecent(int limit) {
        return jdbcTemplate.query(
            VIEW_SELECT + " ORDER BY b.created_at DESC, b.id DESC LIMIT ?",
            VIEW_MAPPER,
            limit
        );
    }

    public Optional<Booking> findById(long id) {
        List<Booking> list = jdbcTemplate.query(
            """
            SELECT id, trip_id, passenger, phone, seat, status, amount, reference, checked_in_at, created_at, cancelled_at, user_id
            FROM bookings WHERE id = ?
            """,
            Booking.ROW_MAPPER,
            id
        );
        return list.stream().findFirst();
    }

    public Optional<Booking> findByIdAndUserId(long id, long userId) {
        List<Booking> list = jdbcTemplate.query(
            """
            SELECT id, trip_id, passenger, phone, seat, status, amount, reference, checked_in_at, created_at, cancelled_at, user_id
            FROM bookings WHERE id = ? AND user_id = ?
            """,
            Booking.ROW_MAPPER,
            id, userId
        );
        return list.stream().findFirst();
    }

    public Optional<BookingView> findViewById(long id) {
        List<BookingView> list = jdbcTemplate.query(
            VIEW_SELECT + " WHERE b.id = ?",
            VIEW_MAPPER,
            id
        );
        return list.stream().findFirst();
    }

    public Optional<BookingView> findViewByIdAndUserId(long id, long userId) {
        List<BookingView> list = jdbcTemplate.query(
            VIEW_SELECT + " WHERE b.id = ? AND b.user_id = ?",
            VIEW_MAPPER,
            id, userId
        );
        return list.stream().findFirst();
    }

    public List<BookingView> findByUser(long userId) {
        return jdbcTemplate.query(
            VIEW_SELECT + " WHERE b.user_id = ? ORDER BY t.depart_at ASC, b.id DESC",
            VIEW_MAPPER,
            userId
        );
    }

    public Optional<BookingView> findViewByReferenceAndPhone(String reference, String phone) {
        if (reference == null || phone == null) {
            return Optional.empty();
        }
        List<BookingView> list = jdbcTemplate.query(
            VIEW_SELECT + " WHERE UPPER(b.reference) = ? AND TRIM(b.phone) = ?",
            VIEW_MAPPER,
            reference.trim().toUpperCase(),
            phone.trim()
        );
        return list.stream().findFirst();
    }

    public List<BookingView> findByTripId(long tripId) {
        return jdbcTemplate.query(
            VIEW_SELECT + " WHERE b.trip_id = ? ORDER BY b.seat ASC, b.id ASC",
            VIEW_MAPPER,
            tripId
        );
    }

    public List<Booking> findActiveUserBookingsForTrip(long tripId) {
        return jdbcTemplate.query(
            """
            SELECT id, trip_id, passenger, phone, seat, status, amount, reference, checked_in_at, created_at, cancelled_at, user_id
            FROM bookings
            WHERE trip_id = ? AND status IN ('CONFIRMED', 'CHECKED_IN') AND user_id IS NOT NULL
            ORDER BY id ASC
            """,
            Booking.ROW_MAPPER,
            tripId
        );
    }

    public List<Integer> findOccupiedSeats(long tripId) {
        return jdbcTemplate.queryForList(
            "SELECT seat FROM occupancy WHERE trip_id = ? AND segment = 1 ORDER BY seat ASC",
            Integer.class,
            tripId
        );
    }

    public int countOccupiedSeats(long tripId) {
        Integer count = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM occupancy WHERE trip_id = ? AND segment = 1",
            Integer.class,
            tripId
        );
        return count != null ? count : 0;
    }

    public int maxOccupiedSeat(long tripId) {
        Integer maxSeat = jdbcTemplate.queryForObject(
            "SELECT COALESCE(MAX(seat), 0) FROM occupancy WHERE trip_id = ? AND segment = 1",
            Integer.class,
            tripId
        );
        return maxSeat != null ? maxSeat : 0;
    }

    public boolean existsByReference(String reference) {
        Integer count = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM bookings WHERE reference = ?",
            Integer.class,
            reference
        );
        return count != null && count > 0;
    }

    public long insertBooking(
        long tripId,
        String passenger,
        String phone,
        int seat,
        BigDecimal amount,
        String reference,
        Instant createdAt,
        Long userId
    ) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        OffsetDateTime createdOdt = OffsetDateTime.ofInstant(createdAt, ZoneOffset.UTC);
        jdbcTemplate.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                """
                INSERT INTO bookings (trip_id, passenger, phone, seat, status, amount, reference, created_at, user_id)
                VALUES (?, ?, ?, ?, 'CONFIRMED', ?, ?, ?, ?)
                """,
                new String[] { "id" }
            );
            ps.setLong(1, tripId);
            ps.setString(2, passenger);
            ps.setString(3, phone);
            ps.setInt(4, seat);
            ps.setBigDecimal(5, amount);
            ps.setString(6, reference);
            ps.setObject(7, createdOdt);
            if (userId != null) {
                ps.setLong(8, userId);
            } else {
                ps.setNull(8, java.sql.Types.BIGINT);
            }
            return ps;
        }, keyHolder);
        return keyHolder.getKey().longValue();
    }

    public void insertOccupancy(long tripId, int seat, long bookingId) {
        jdbcTemplate.update(
            "INSERT INTO occupancy (trip_id, seat, segment, booking_id) VALUES (?, ?, 1, ?)",
            tripId, seat, bookingId
        );
    }

    public void deleteOccupancyByBookingId(long bookingId) {
        jdbcTemplate.update("DELETE FROM occupancy WHERE booking_id = ?", bookingId);
    }

    public void markCheckedIn(long bookingId, Instant checkedInAt) {
        jdbcTemplate.update(
            "UPDATE bookings SET status = 'CHECKED_IN', checked_in_at = ? WHERE id = ?",
            OffsetDateTime.ofInstant(checkedInAt, ZoneOffset.UTC),
            bookingId
        );
    }

    public void markCancelled(long bookingId, Instant cancelledAt) {
        jdbcTemplate.update(
            "UPDATE bookings SET status = 'CANCELLED', cancelled_at = ? WHERE id = ?",
            OffsetDateTime.ofInstant(cancelledAt, ZoneOffset.UTC),
            bookingId
        );
    }

    public Map<BookingStatus, Long> countByStatus() {
        Map<BookingStatus, Long> counts = new EnumMap<>(BookingStatus.class);
        for (BookingStatus status : BookingStatus.values()) {
            counts.put(status, 0L);
        }
        jdbcTemplate.query(
            "SELECT status, COUNT(*) AS cnt FROM bookings GROUP BY status",
            rs -> {
                BookingStatus status = BookingStatus.valueOf(rs.getString("status"));
                counts.put(status, rs.getLong("cnt"));
            }
        );
        return counts;
    }

    public BigDecimal sumActiveRevenue() {
        BigDecimal sum = jdbcTemplate.queryForObject(
            "SELECT COALESCE(SUM(amount), 0) FROM bookings WHERE status <> 'CANCELLED'",
            BigDecimal.class
        );
        return sum != null ? sum : BigDecimal.ZERO;
    }
}
