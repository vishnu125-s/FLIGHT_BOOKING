package com.flight_booking;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.flight_booking.model.Booking;
import com.flight_booking.model.BookingStatus;
import com.flight_booking.model.BookingView;
import com.flight_booking.service.BookingService;
import com.flight_booking.service.TripService;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class BookingServiceIntegrationTest {

    @Autowired
    private TripService tripService;

    @Autowired
    private BookingService bookingService;

    @Autowired
    private Clock clock;

    @Test
    void sameSeatTwiceIsRejectedAndCancelFreesSeat() {
        long tripId = createFutureTrip(10, 12);

        Booking first = bookingService.createBooking(tripId, "Alice Smith", "5551001001", 4);
        assertEquals(4, first.seat());
        assertEquals(BookingStatus.CONFIRMED, first.status());

        assertThrows(
            IllegalArgumentException.class,
            () -> bookingService.createBooking(tripId, "Bob Jones", "5551001002", 4)
        );

        bookingService.cancelBooking(first.id());
        BookingView cancelledView = bookingService.getBookingView(first.id());
        assertEquals(BookingStatus.CANCELLED, cancelledView.status());

        Booking rebooked = bookingService.createBooking(tripId, "Bob Jones", "5551001002", 4);
        assertEquals(4, rebooked.seat());
        assertEquals(BookingStatus.CONFIRMED, rebooked.status());
    }

    @Test
    void concurrentSameSeatRaceAllowsExactlyOneWinner() throws Exception {
        long tripId = createFutureTrip(12, 18);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Callable<Boolean> taskA = () -> {
                ready.countDown();
                start.await();
                try {
                    bookingService.createBooking(tripId, "Runner A", "5552001001", 7);
                    return true;
                } catch (IllegalArgumentException ex) {
                    return false;
                }
            };
            Callable<Boolean> taskB = () -> {
                ready.countDown();
                start.await();
                try {
                    bookingService.createBooking(tripId, "Runner B", "5552001002", 7);
                    return true;
                } catch (IllegalArgumentException ex) {
                    return false;
                }
            };

            List<Future<Boolean>> futures = new ArrayList<>();
            futures.add(pool.submit(taskA));
            futures.add(pool.submit(taskB));
            ready.await();
            start.countDown();

            int winners = 0;
            for (Future<Boolean> f : futures) {
                if (Boolean.TRUE.equals(f.get())) {
                    winners++;
                }
            }
            assertEquals(1, winners);
            assertTrue(bookingService.occupiedSeatsForTrip(tripId).contains(7));
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void checkInWindowAndDoubleCheckInAreEnforced() {
        long openTripId = createFutureTrip(3, 12);
        Booking openBooking = bookingService.createBooking(openTripId, "Clara Oswald", "5553001001", 0);
        assertEquals(1, openBooking.seat());

        bookingService.checkIn(openBooking.id());
        BookingView checkedIn = bookingService.getBookingView(openBooking.id());
        assertEquals(BookingStatus.CHECKED_IN, checkedIn.status());
        assertNotNull(checkedIn.checkedInAt());

        assertThrows(IllegalArgumentException.class, () -> bookingService.checkIn(openBooking.id()));

        long closedTripId = createFutureTripMinutes(30, 12);
        Booking lateBooking = bookingService.createBooking(closedTripId, "Dan Lewis", "5553001002", 2);
        assertThrows(IllegalArgumentException.class, () -> bookingService.checkIn(lateBooking.id()));
    }

    @Test
    void pnrTrackingFindsMatchingAndRejectsUnknown() {
        long tripId = createFutureTrip(15, 12);
        Booking created = bookingService.createBooking(tripId, "Grace Hopper", "9988776655", 5);

        BookingView found = bookingService.trackBooking(created.reference().toLowerCase(), "9988776655");
        assertEquals(created.id(), found.id());
        assertEquals("1E", found.seatLabel());

        assertThrows(
            IllegalArgumentException.class,
            () -> bookingService.trackBooking("UNKNOWN9", "9988776655")
        );
        assertThrows(
            IllegalArgumentException.class,
            () -> bookingService.trackBooking(created.reference(), "0000000000")
        );
    }

    private long createFutureTrip(int hoursFromNow, int capacity) {
        Instant departAt = Instant.now(clock).plus(hoursFromNow, ChronoUnit.HOURS);
        return tripService.createTrip(
            "TEST-" + System.nanoTime(),
            "BOS",
            "ORD",
            departAt,
            capacity,
            new BigDecimal("199.00")
        );
    }

    private long createFutureTripMinutes(int minutesFromNow, int capacity) {
        Instant departAt = Instant.now(clock).plus(minutesFromNow, ChronoUnit.MINUTES);
        return tripService.createTrip(
            "TEST-MIN-" + System.nanoTime(),
            "BOS",
            "ORD",
            departAt,
            capacity,
            new BigDecimal("199.00")
        );
    }
}
