package com.flight_booking.service;

import com.flight_booking.model.BookingStatus;
import com.flight_booking.model.CheckInState;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

public final class BookingRules {

    private static final String PNR_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int PNR_LENGTH = 8;

    private BookingRules() {}

    public static void validateTripDepartureInFuture(Instant departAt, Instant now) {
        if (departAt == null || !departAt.isAfter(now)) {
            throw new IllegalArgumentException("Departure time must be in the future.");
        }
    }

    public static void validateBookingOpen(Instant departAt, Instant now) {
        if (departAt == null || !departAt.isAfter(now)) {
            throw new IllegalArgumentException("Booking is closed because this flight has already departed.");
        }
    }

    public static CheckInState checkInState(Instant departAt, Instant now, int opensHours, int closesHours) {
        if (departAt == null || now == null) {
            return CheckInState.CLOSED;
        }
        Instant opensAt = departAt.minus(opensHours, ChronoUnit.HOURS);
        Instant closesAt = departAt.minus(closesHours, ChronoUnit.HOURS);
        if (now.isBefore(opensAt)) {
            return CheckInState.NOT_OPEN_YET;
        }
        if (!now.isBefore(closesAt)) {
            return CheckInState.CLOSED;
        }
        return CheckInState.OPEN;
    }

    public static void validateCheckIn(
        BookingStatus status,
        Instant departAt,
        Instant now,
        int opensHours,
        int closesHours
    ) {
        if (status == BookingStatus.CHECKED_IN) {
            throw new IllegalArgumentException("Passenger is already checked in.");
        }
        if (status == BookingStatus.CANCELLED) {
            throw new IllegalArgumentException("Cancelled bookings cannot be checked in.");
        }
        if (status != BookingStatus.CONFIRMED) {
            throw new IllegalArgumentException("Only confirmed bookings can be checked in.");
        }
        CheckInState state = checkInState(departAt, now, opensHours, closesHours);
        if (state == CheckInState.NOT_OPEN_YET) {
            throw new IllegalArgumentException(
                "Check-in is not open yet. It opens " + opensHours + " hours before departure."
            );
        }
        if (state == CheckInState.CLOSED) {
            throw new IllegalArgumentException(
                "Check-in is closed. Check-in closes " + closesHours + " hour"
                    + (closesHours == 1 ? "" : "s") + " before departure."
            );
        }
    }

    public static void validateCancellation(BookingStatus status, Instant departAt, Instant now) {
        if (status == BookingStatus.CANCELLED) {
            throw new IllegalArgumentException("This booking is already cancelled.");
        }
        if (departAt == null || !departAt.isAfter(now)) {
            throw new IllegalArgumentException("Bookings cannot be cancelled after departure.");
        }
    }

    public static String seatLabel(int seat) {
        if (seat <= 0) {
            throw new IllegalArgumentException("Seat number must be positive.");
        }
        int row = (seat - 1) / 6 + 1;
        char letter = "ABCDEF".charAt((seat - 1) % 6);
        return row + String.valueOf(letter);
    }

    public static String seatPosition(int seat) {
        if (seat <= 0) {
            throw new IllegalArgumentException("Seat number must be positive.");
        }
        int col = (seat - 1) % 6;
        if (col == 0 || col == 5) {
            return "Window";
        }
        if (col == 1 || col == 4) {
            return "Middle";
        }
        return "Aisle";
    }

    public static String generateReference(SecureRandom random) {
        StringBuilder sb = new StringBuilder(PNR_LENGTH);
        for (int i = 0; i < PNR_LENGTH; i++) {
            sb.append(PNR_ALPHABET.charAt(random.nextInt(PNR_ALPHABET.length())));
        }
        return sb.toString();
    }
}
