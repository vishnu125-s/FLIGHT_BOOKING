package com.flight_booking.service;

import com.flight_booking.model.BoardingPass;
import com.flight_booking.model.BoardingPassStatus;
import com.flight_booking.model.BoardingScan;
import com.flight_booking.model.Booking;
import com.flight_booking.model.BookingStatus;
import com.flight_booking.model.BookingView;
import com.flight_booking.model.ScanResult;
import com.flight_booking.model.TripStatus;
import com.flight_booking.repository.BoardingPassRepository;
import com.flight_booking.repository.BookingRepository;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BoardingPassService {

    public static final String QR_PREFIX = "SKY1.";
    private static final int TOKEN_BYTES = 32;

    private final BoardingPassRepository boardingPassRepository;
    private final BookingRepository bookingRepository;
    private final SecureRandom secureRandom;
    private final Clock clock;

    public BoardingPassService(
        BoardingPassRepository boardingPassRepository,
        BookingRepository bookingRepository,
        SecureRandom secureRandom,
        Clock clock
    ) {
        this.boardingPassRepository = boardingPassRepository;
        this.bookingRepository = bookingRepository;
        this.secureRandom = secureRandom;
        this.clock = clock;
    }

    @Transactional
    public BoardingPass issueIfCheckedIn(long bookingId) {
        Optional<BoardingPass> existing = boardingPassRepository.findByBookingId(bookingId);
        if (existing.isPresent()) {
            return existing.get();
        }
        byte[] bytes = new byte[TOKEN_BYTES];
        secureRandom.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        boardingPassRepository.insertIdempotent(bookingId, token, Instant.now(clock));
        return boardingPassRepository.findByBookingId(bookingId)
            .orElseThrow(() -> new IllegalStateException("Failed to issue boarding pass."));
    }

    @Transactional
    public Optional<BoardingPass> getOrIssueForOwner(long bookingId, long userId) {
        Booking booking = bookingRepository.findByIdAndUserId(bookingId, userId)
            .orElseThrow(() -> new ResourceNotFoundException("Booking not found."));
        return getOrIssueForBooking(booking);
    }

    @Transactional
    public Optional<BoardingPass> getOrIssueForAdmin(long bookingId) {
        Booking booking = bookingRepository.findById(bookingId)
            .orElseThrow(() -> new IllegalArgumentException("Booking not found."));
        return getOrIssueForBooking(booking);
    }

    private Optional<BoardingPass> getOrIssueForBooking(Booking booking) {
        if (booking.status() == BookingStatus.CHECKED_IN) {
            return Optional.of(issueIfCheckedIn(booking.id()));
        }
        return boardingPassRepository.findByBookingId(booking.id());
    }

    public String qrPayload(BoardingPass pass) {
        return QR_PREFIX + pass.token();
    }

    public String renderQrSvg(String payload, int size) {
        BitMatrix matrix = encode(payload, size);
        int w = matrix.getWidth();
        int h = matrix.getHeight();
        StringBuilder sb = new StringBuilder(w * 12);
        sb.append("<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 ")
            .append(w).append(' ').append(h)
            .append("\" width=\"").append(size).append("\" height=\"").append(size)
            .append("\" role=\"img\" aria-label=\"QR Boarding Pass\">")
            .append("<rect width=\"100%\" height=\"100%\" fill=\"#ffffff\"/>")
            .append("<path fill=\"#0B1B3A\" d=\"");
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                if (matrix.get(x, y)) {
                    sb.append('M').append(x).append(',').append(y).append("h1v1h-1z");
                }
            }
        }
        sb.append("\"/></svg>");
        return sb.toString();
    }

    public byte[] renderQrPng(String payload, int size) {
        BitMatrix matrix = encode(payload, size);
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            MatrixToImageWriter.writeToStream(matrix, "PNG", out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("Could not generate QR PNG.", ex);
        }
    }

    private BitMatrix encode(String payload, int size) {
        try {
            return new QRCodeWriter().encode(
                payload,
                BarcodeFormat.QR_CODE,
                size,
                size,
                Map.of(EncodeHintType.MARGIN, 1)
            );
        } catch (WriterException ex) {
            throw new IllegalStateException("Could not encode QR payload.", ex);
        }
    }

    @Transactional
    public ScanResult verifyAndBoard(String rawInput, Long expectedTripId, String scannedBy) {
        Instant now = Instant.now(clock);
        String actor = (scannedBy != null && !scannedBy.isBlank()) ? scannedBy : "admin";
        String trimmed = rawInput != null ? rawInput.trim() : "";
        String prefix = trimmed.length() > 16 ? trimmed.substring(0, 16) : trimmed;

        if (!trimmed.startsWith(QR_PREFIX)) {
            boardingPassRepository.insertScan(expectedTripId, prefix, "REJECTED", "INVALID_FORMAT", actor, now);
            return new ScanResult(false, "INVALID_FORMAT", null, null, null, null, null);
        }
        String token = trimmed.substring(QR_PREFIX.length());
        if (token.length() < 16 || !token.matches("^[A-Za-z0-9_-]+$")) {
            boardingPassRepository.insertScan(expectedTripId, prefix, "REJECTED", "INVALID_FORMAT", actor, now);
            return new ScanResult(false, "INVALID_FORMAT", null, null, null, null, null);
        }

        Optional<BoardingPass> optPass = boardingPassRepository.findByToken(token);
        if (optPass.isEmpty()) {
            boardingPassRepository.insertScan(expectedTripId, prefix, "REJECTED", "NOT_FOUND", actor, now);
            return new ScanResult(false, "NOT_FOUND", null, null, null, null, null);
        }

        BoardingPass pass = optPass.get();
        BookingView booking = bookingRepository.findViewById(pass.bookingId()).orElse(null);
        if (booking == null) {
            boardingPassRepository.insertScan(expectedTripId, prefix, "REJECTED", "NOT_FOUND", actor, now);
            return new ScanResult(false, "NOT_FOUND", null, null, null, null, null);
        }

        if (booking.status() == BookingStatus.CANCELLED) {
            boardingPassRepository.insertScan(booking.tripId(), prefix, "REJECTED", "BOOKING_CANCELLED", actor, now);
            return new ScanResult(false, "BOOKING_CANCELLED", booking.passenger(), booking.tripName(), booking.seatLabel(), booking.reference(), null);
        }
        if (booking.tripStatus() == TripStatus.CANCELLED) {
            boardingPassRepository.insertScan(booking.tripId(), prefix, "REJECTED", "FLIGHT_CANCELLED", actor, now);
            return new ScanResult(false, "FLIGHT_CANCELLED", booking.passenger(), booking.tripName(), booking.seatLabel(), booking.reference(), null);
        }
        if (expectedTripId != null && booking.tripId() != expectedTripId) {
            boardingPassRepository.insertScan(expectedTripId, prefix, "REJECTED", "WRONG_FLIGHT", actor, now);
            return new ScanResult(false, "WRONG_FLIGHT", booking.passenger(), booking.tripName(), booking.seatLabel(), booking.reference(), null);
        }
        if (pass.status() == BoardingPassStatus.VOID) {
            boardingPassRepository.insertScan(booking.tripId(), prefix, "REJECTED", "VOID", actor, now);
            return new ScanResult(false, "VOID", booking.passenger(), booking.tripName(), booking.seatLabel(), booking.reference(), null);
        }
        if (pass.status() == BoardingPassStatus.BOARDED) {
            boardingPassRepository.insertScan(booking.tripId(), prefix, "REJECTED", "ALREADY_BOARDED", actor, now);
            return new ScanResult(false, "ALREADY_BOARDED", booking.passenger(), booking.tripName(), booking.seatLabel(), booking.reference(), pass.boardedAt());
        }

        int updated = boardingPassRepository.markBoardedIfIssued(token, now, actor);
        if (updated != 1) {
            BoardingPass current = boardingPassRepository.findByToken(token).orElse(pass);
            String reason = current.status() == BoardingPassStatus.VOID ? "VOID" : "ALREADY_BOARDED";
            boardingPassRepository.insertScan(booking.tripId(), prefix, "REJECTED", reason, actor, now);
            return new ScanResult(false, reason, booking.passenger(), booking.tripName(), booking.seatLabel(), booking.reference(), current.boardedAt());
        }

        boardingPassRepository.insertScan(booking.tripId(), prefix, "ACCEPTED", "OK", actor, now);
        return new ScanResult(true, "OK", booking.passenger(), booking.tripName(), booking.seatLabel(), booking.reference(), now);
    }

    public List<BoardingScan> recentScans(int limit) {
        return boardingPassRepository.findRecentScans(limit);
    }
}
