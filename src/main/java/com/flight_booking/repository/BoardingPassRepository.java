package com.flight_booking.repository;

import com.flight_booking.model.BoardingPass;
import com.flight_booking.model.BoardingScan;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class BoardingPassRepository {

    private final JdbcTemplate jdbcTemplate;

    public BoardingPassRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void insertIdempotent(long bookingId, String token, Instant issuedAt) {
        try {
            jdbcTemplate.update(
                """
                INSERT INTO boarding_passes (booking_id, token, status, issued_at)
                VALUES (?, ?, 'ISSUED', ?)
                """,
                bookingId,
                token,
                OffsetDateTime.ofInstant(issuedAt, ZoneOffset.UTC)
            );
        } catch (DuplicateKeyException ignored) {
            // Pass already issued for this booking
        }
    }

    public Optional<BoardingPass> findByBookingId(long bookingId) {
        List<BoardingPass> list = jdbcTemplate.query(
            """
            SELECT id, booking_id, token, status, issued_at, boarded_at, boarded_by
            FROM boarding_passes WHERE booking_id = ?
            """,
            BoardingPass.ROW_MAPPER,
            bookingId
        );
        return list.stream().findFirst();
    }

    public Optional<BoardingPass> findByToken(String token) {
        List<BoardingPass> list = jdbcTemplate.query(
            """
            SELECT id, booking_id, token, status, issued_at, boarded_at, boarded_by
            FROM boarding_passes WHERE token = ?
            """,
            BoardingPass.ROW_MAPPER,
            token
        );
        return list.stream().findFirst();
    }

    public int markBoardedIfIssued(String token, Instant boardedAt, String boardedBy) {
        return jdbcTemplate.update(
            """
            UPDATE boarding_passes
            SET status = 'BOARDED', boarded_at = ?, boarded_by = ?
            WHERE token = ? AND status = 'ISSUED'
            """,
            OffsetDateTime.ofInstant(boardedAt, ZoneOffset.UTC),
            boardedBy,
            token
        );
    }

    public void voidByBookingId(long bookingId) {
        jdbcTemplate.update(
            "UPDATE boarding_passes SET status = 'VOID' WHERE booking_id = ?",
            bookingId
        );
    }

    public void voidByTripId(long tripId) {
        jdbcTemplate.update(
            """
            UPDATE boarding_passes
            SET status = 'VOID'
            WHERE booking_id IN (SELECT id FROM bookings WHERE trip_id = ?)
            """,
            tripId
        );
    }

    public void insertScan(Long tripId, String tokenPrefix, String result, String reason, String scannedBy, Instant scannedAt) {
        jdbcTemplate.update(
            """
            INSERT INTO boarding_scans (trip_id, token_prefix, result, reason, scanned_by, scanned_at)
            VALUES (?, ?, ?, ?, ?, ?)
            """,
            tripId,
            tokenPrefix,
            result,
            reason,
            scannedBy,
            OffsetDateTime.ofInstant(scannedAt, ZoneOffset.UTC)
        );
    }

    public List<BoardingScan> findRecentScans(int limit) {
        return jdbcTemplate.query(
            """
            SELECT id, trip_id, token_prefix, result, reason, scanned_by, scanned_at
            FROM boarding_scans
            ORDER BY scanned_at DESC, id DESC
            LIMIT ?
            """,
            BoardingScan.ROW_MAPPER,
            limit
        );
    }
}
