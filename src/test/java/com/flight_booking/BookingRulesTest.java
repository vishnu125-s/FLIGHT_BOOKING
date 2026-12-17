package com.flight_booking;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.flight_booking.model.BookingStatus;
import com.flight_booking.model.CheckInState;
import com.flight_booking.service.BookingRules;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.Test;

class BookingRulesTest {

    @Test
    void checkInThreeHoursBeforeIsAllowed() {
        Instant now = Instant.parse("2026-12-20T09:00:00Z");
        Instant departAt = now.plus(3, ChronoUnit.HOURS);

        assertEquals(CheckInState.OPEN, BookingRules.checkInState(departAt, now, 48, 1));
        assertDoesNotThrow(() -> BookingRules.validateCheckIn(BookingStatus.CONFIRMED, departAt, now, 48, 1));
    }

    @Test
    void checkInThirtyMinutesBeforeIsRejected() {
        Instant now = Instant.parse("2026-12-20T11:30:00Z");
        Instant departAt = now.plus(30, ChronoUnit.MINUTES);

        assertEquals(CheckInState.CLOSED, BookingRules.checkInState(departAt, now, 48, 1));
        assertThrows(
            IllegalArgumentException.class,
            () -> BookingRules.validateCheckIn(BookingStatus.CONFIRMED, departAt, now, 48, 1)
        );
    }

    @Test
    void checkInTooEarlyIsNotOpenYet() {
        Instant now = Instant.parse("2026-12-18T09:00:00Z");
        Instant departAt = now.plus(50, ChronoUnit.HOURS);

        assertEquals(CheckInState.NOT_OPEN_YET, BookingRules.checkInState(departAt, now, 48, 1));
        assertThrows(
            IllegalArgumentException.class,
            () -> BookingRules.validateCheckIn(BookingStatus.CONFIRMED, departAt, now, 48, 1)
        );
    }

    @Test
    void windowMiddleAndAisleSeatMappingIsAccurate() {
        assertEquals("1A", BookingRules.seatLabel(1));
        assertEquals("Window", BookingRules.seatPosition(1));

        assertEquals("1B", BookingRules.seatLabel(2));
        assertEquals("Middle", BookingRules.seatPosition(2));

        assertEquals("1C", BookingRules.seatLabel(3));
        assertEquals("Aisle", BookingRules.seatPosition(3));

        assertEquals("1D", BookingRules.seatLabel(4));
        assertEquals("Aisle", BookingRules.seatPosition(4));

        assertEquals("1E", BookingRules.seatLabel(5));
        assertEquals("Middle", BookingRules.seatPosition(5));

        assertEquals("1F", BookingRules.seatLabel(6));
        assertEquals("Window", BookingRules.seatPosition(6));

        // Seat 81 -> (81-1)/6 + 1 = 14, (81-1)%6 = 2 -> C
        assertEquals("14C", BookingRules.seatLabel(81));
        assertEquals("Aisle", BookingRules.seatPosition(81));
    }
}
