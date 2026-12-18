package com.flight_booking;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.flight_booking.model.AppUser;
import com.flight_booking.model.Booking;
import com.flight_booking.model.Trip;
import com.flight_booking.model.TripStatus;
import com.flight_booking.model.WaitlistEntry;
import com.flight_booking.model.WaitlistStatus;
import com.flight_booking.model.WaitlistView;
import com.flight_booking.repository.WaitlistRepository;
import com.flight_booking.service.BookingService;
import com.flight_booking.service.TripService;
import com.flight_booking.service.UserService;
import com.flight_booking.service.WaitlistService;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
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
class WaitlistTest {

    @Autowired
    private TripService tripService;

    @Autowired
    private BookingService bookingService;

    @Autowired
    private WaitlistService waitlistService;

    @Autowired
    private WaitlistRepository waitlistRepository;

    @Autowired
    private UserService userService;

    @Autowired
    private Clock clock;

    @Test
    void joinOnlyWhenFullDuplicateRejectedAndPositionsComputed() {
        AppUser u1 = register("wl_u1");
        AppUser u2 = register("wl_u2");
        long tripId = tripService.createTrip("SK-WL1-" + System.nanoTime(), "BOS", "JFK", Instant.now(clock).plus(10, ChronoUnit.HOURS), 2, new BigDecimal("140.00"));

        // Not full yet -> join rejected
        assertThrows(IllegalArgumentException.class, () -> waitlistService.join(tripId, u1));

        bookingService.createBooking(tripId, "Seat 1", "9001001001", 1);
        bookingService.createBooking(tripId, "Seat 2", "9001001002", 2);

        WaitlistEntry e1 = waitlistService.join(tripId, u1);
        WaitlistEntry e2 = waitlistService.join(tripId, u2);
        assertEquals(WaitlistStatus.WAITING, e1.status());

        // Duplicate join rejected
        assertThrows(IllegalArgumentException.class, () -> waitlistService.join(tripId, u1));

        List<WaitlistView> tripList = waitlistService.listForTrip(tripId);
        assertEquals(2, tripList.size());
        assertEquals(1, tripList.get(0).position());
        assertEquals(2, tripList.get(1).position());
    }

    @Test
    void cancelPromotesFirstDeclinePromotesSecondAndAcceptWithTakenSeatKeepsOffer() {
        AppUser u1 = register("wl_acc1");
        AppUser u2 = register("wl_acc2");
        long tripId = tripService.createTrip("SK-WL2-" + System.nanoTime(), "JFK", "LHR", Instant.now(clock).plus(10, ChronoUnit.HOURS), 2, new BigDecimal("400.00"));

        Booking b1 = bookingService.createBooking(tripId, "Holder 1", "9002001001", 1);
        Booking b2 = bookingService.createBooking(tripId, "Holder 2", "9002001002", 2);

        WaitlistEntry e1 = waitlistService.join(tripId, u1);
        WaitlistEntry e2 = waitlistService.join(tripId, u2);

        // Cancel b1 -> promotes e1 to OFFERED
        bookingService.cancelBooking(b1.id());
        WaitlistEntry e1Offered = waitlistRepository.findByIdAndUserId(e1.id(), u1.id()).orElseThrow();
        assertEquals(WaitlistStatus.OFFERED, e1Offered.status());

        // Offered capacity blocks walk-in booking
        Trip trip = tripService.getTrip(tripId);
        assertEquals(0, bookingService.availableSeats(trip));
        assertThrows(IllegalArgumentException.class, () -> bookingService.createBooking(tripId, "Walk In", "9002009999", 1));

        // Decline e1 -> promotes e2 to OFFERED
        waitlistService.decline(e1.id(), u1.id());
        WaitlistEntry e1Declined = waitlistRepository.findByIdAndUserId(e1.id(), u1.id()).orElseThrow();
        WaitlistEntry e2Offered = waitlistRepository.findByIdAndUserId(e2.id(), u2.id()).orElseThrow();
        assertEquals(WaitlistStatus.DECLINED, e1Declined.status());
        assertEquals(WaitlistStatus.OFFERED, e2Offered.status());

        // Accept with already-taken seat 2 -> throws, keeps offer OFFERED
        assertThrows(
            IllegalArgumentException.class,
            () -> bookingService.acceptWaitlistOffer(e2.id(), u2.id(), u2.fullName(), u2.phone(), 2)
        );
        assertEquals(WaitlistStatus.OFFERED, waitlistRepository.findByIdAndUserId(e2.id(), u2.id()).orElseThrow().status());

        // Accept with free seat 1 -> creates booking & marks ACCEPTED
        Booking acceptedBooking = bookingService.acceptWaitlistOffer(e2.id(), u2.id(), u2.fullName(), u2.phone(), 1);
        assertEquals(1, acceptedBooking.seat());
        WaitlistEntry e2Accepted = waitlistRepository.findByIdAndUserId(e2.id(), u2.id()).orElseThrow();
        assertEquals(WaitlistStatus.ACCEPTED, e2Accepted.status());
        assertEquals(acceptedBooking.id(), e2Accepted.bookingId());

        // Cancel b2 -> no WAITING entries left -> availableSeats becomes 1
        bookingService.cancelBooking(b2.id());
        assertEquals(1, bookingService.availableSeats(tripService.getTrip(tripId)));
    }

    @Test
    void expiredOfferPromotesNextAndCancelledFlightCancelsOffers() {
        AppUser u1 = register("wl_exp1");
        AppUser u2 = register("wl_exp2");
        long tripId = tripService.createTrip("SK-WL3-" + System.nanoTime(), "ORD", "MIA", Instant.now(clock).plus(10, ChronoUnit.HOURS), 1, new BigDecimal("220.00"));

        Booking b1 = bookingService.createBooking(tripId, "Holder", "9003001001", 1);
        WaitlistEntry e1 = waitlistService.join(tripId, u1);
        WaitlistEntry e2 = waitlistService.join(tripId, u2);

        bookingService.cancelBooking(b1.id());
        assertEquals(WaitlistStatus.OFFERED, waitlistRepository.findByIdAndUserId(e1.id(), u1.id()).orElseThrow().status());

        // Force offer_expires_at into the past, then run expiry
        waitlistRepository.updateOfferExpiry(e1.id(), Instant.now(clock).minus(1, ChronoUnit.MINUTES));
        int expiredCount = waitlistService.expireOverdueOffers();
        assertTrue(expiredCount >= 1);

        assertEquals(WaitlistStatus.EXPIRED, waitlistRepository.findByIdAndUserId(e1.id(), u1.id()).orElseThrow().status());
        assertEquals(WaitlistStatus.OFFERED, waitlistRepository.findByIdAndUserId(e2.id(), u2.id()).orElseThrow().status());

        // Cancelling the flight cancels remaining OFFERED/WAITING entries
        tripService.updateStatus(tripId, TripStatus.CANCELLED, null, "Weather");
        assertEquals(WaitlistStatus.CANCELLED, waitlistRepository.findByIdAndUserId(e2.id(), u2.id()).orElseThrow().status());
    }

    @Test
    void concurrentAcceptAndWalkInNeverOverbooks() throws Exception {
        AppUser u1 = register("wl_race1");
        long tripId = tripService.createTrip("SK-WLR-" + System.nanoTime(), "DEN", "SFO", Instant.now(clock).plus(10, ChronoUnit.HOURS), 1, new BigDecimal("180.00"));
        Booking b1 = bookingService.createBooking(tripId, "Holder", "9004001001", 1);
        WaitlistEntry e1 = waitlistService.join(tripId, u1);
        bookingService.cancelBooking(b1.id());

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Callable<Boolean> acceptTask = () -> {
                ready.countDown();
                start.await();
                try {
                    bookingService.acceptWaitlistOffer(e1.id(), u1.id(), u1.fullName(), u1.phone(), 1);
                    return true;
                } catch (IllegalArgumentException ex) {
                    return false;
                }
            };
            Callable<Boolean> walkInTask = () -> {
                ready.countDown();
                start.await();
                try {
                    bookingService.createBooking(tripId, "Walk In", "9004009999", 1);
                    return true;
                } catch (IllegalArgumentException ex) {
                    return false;
                }
            };
            Future<Boolean> f1 = pool.submit(acceptTask);
            Future<Boolean> f2 = pool.submit(walkInTask);
            ready.await();
            start.countDown();

            int wins = (Boolean.TRUE.equals(f1.get()) ? 1 : 0) + (Boolean.TRUE.equals(f2.get()) ? 1 : 0);
            assertEquals(1, wins);
            assertEquals(1, bookingService.occupiedSeatsForTrip(tripId).size());
        } finally {
            pool.shutdownNow();
        }
    }

    private AppUser register(String prefix) {
        String uname = prefix + "_" + System.nanoTime();
        AppUser user = userService.registerPassenger("Test " + prefix, "9888777666", uname, "password123", "password123");
        assertNotNull(user);
        return user;
    }
}
