package com.flight_booking;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.flight_booking.model.AppUser;
import com.flight_booking.model.Booking;
import com.flight_booking.model.CheckInState;
import com.flight_booking.model.Notification;
import com.flight_booking.model.Trip;
import com.flight_booking.model.TripStatus;
import com.flight_booking.repository.TripRepository;
import com.flight_booking.service.BookingService;
import com.flight_booking.service.NotificationService;
import com.flight_booking.service.ResourceNotFoundException;
import com.flight_booking.service.TripService;
import com.flight_booking.service.UserService;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

@SpringBootTest
class DelayAlertsTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private TripService tripService;

    @Autowired
    private TripRepository tripRepository;

    @Autowired
    private BookingService bookingService;

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private UserService userService;

    @Autowired
    private Clock clock;

    private MockMvc mockMvc;

    @BeforeEach
    void setup() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
            .apply(springSecurity())
            .build();
    }

    @Test
    void delayCreatesOneNotificationPerAccountAndIsIdempotentForSameTime() {
        String u1Name = "delay_u1_" + System.nanoTime();
        String u2Name = "delay_u2_" + System.nanoTime();
        AppUser u1 = userService.registerPassenger("Delay One", "9100000001", u1Name, "password123", "password123");
        AppUser u2 = userService.registerPassenger("Delay Two", "9100000002", u2Name, "password123", "password123");

        Instant orig = Instant.now(clock).plus(10, ChronoUnit.HOURS);
        long tripId = tripService.createTrip("SK-DEL-" + System.nanoTime(), "JFK", "BOS", orig, 12, new BigDecimal("199.00"));

        bookingService.createBooking(tripId, u1.fullName(), u1.phone(), 1, u1.id());
        bookingService.createBooking(tripId, u2.fullName(), u2.phone(), 2, u2.id());
        // Walk-in booking (userId = null) should not create a user notification
        bookingService.createBooking(tripId, "Walk In", "9100000099", 3, null);

        Instant rev1 = orig.plus(2, ChronoUnit.HOURS);
        int count1 = tripService.updateStatus(tripId, TripStatus.DELAYED, rev1, "Weather");
        assertEquals(2, count1);

        // Saving same status + same revised time adds 0 new notifications
        int countRepeat = tripService.updateStatus(tripId, TripStatus.DELAYED, rev1, "Weather");
        assertEquals(0, countRepeat);

        // New revised time adds 1 new notification per account
        Instant rev2 = orig.plus(4, ChronoUnit.HOURS);
        int count2 = tripService.updateStatus(tripId, TripStatus.DELAYED, rev2, "Crew delay");
        assertEquals(2, count2);

        List<Notification> u1Notifs = notificationService.listForUser(u1.id());
        assertEquals(2, u1Notifs.size());
        assertEquals(2, notificationService.countUnread(u1.id()));

        // Ownership check: u2 cannot mark u1's notification read -> 404
        long nId = u1Notifs.getFirst().id();
        assertThrows(ResourceNotFoundException.class, () -> notificationService.markRead(nId, u2.id()));
    }

    @Test
    void effectiveDepartureDrivesCheckInAndDepartedAndTrackBanner() throws Exception {
        String uName = "eff_u_" + System.nanoTime();
        AppUser u = userService.registerPassenger("Eff User", "9200000001", uName, "password123", "password123");

        // Original departure 30 minutes from now (check-in closed), then delayed +3h (check-in opens!)
        Instant orig = Instant.now(clock).plus(30, ChronoUnit.MINUTES);
        long tripId = tripService.createTrip("SK-EFF-" + System.nanoTime(), "SFO", "SEA", orig, 12, new BigDecimal("150.00"));
        Booking b = bookingService.createBooking(tripId, u.fullName(), u.phone(), 1, u.id());

        assertEquals(CheckInState.CLOSED, bookingService.checkInStateFor(tripService.getTrip(tripId).effectiveDeparture()));

        Instant revised = Instant.now(clock).plus(3, ChronoUnit.HOURS);
        tripService.updateStatus(tripId, TripStatus.DELAYED, revised, "ATC hold");

        Trip updated = tripService.getTrip(tripId);
        assertFalse(updated.isDeparted(Instant.now(clock)));
        assertEquals(CheckInState.OPEN, bookingService.checkInStateFor(updated.effectiveDeparture()));

        bookingService.checkInForUser(b.id(), u.id());

        // Guest /track shows delay banner
        mockMvc.perform(post("/track")
                .with(csrf())
                .param("reference", b.reference())
                .param("phone", u.phone()))
            .andExpect(status().isOk())
            .andExpect(content().string(containsString("Flight Delayed")))
            .andExpect(content().string(containsString("ATC hold")));

        // Ownership 404 on notification endpoint
        long notifId = notificationService.listForUser(u.id()).getFirst().id();
        String other = "other_" + System.nanoTime();
        userService.registerPassenger("Other", "9200000002", other, "password123", "password123");
        mockMvc.perform(post("/passenger/notifications/" + notifId + "/read")
                .with(user(other).roles("PASSENGER"))
                .with(csrf()))
            .andExpect(status().isNotFound());
    }

    @Test
    void cancelledFlightBlocksBookingAndCheckInButAllowsOwnerCancel() {
        String uName = "can_u_" + System.nanoTime();
        AppUser u = userService.registerPassenger("Can User", "9300000001", uName, "password123", "password123");

        Instant orig = Instant.now(clock).plus(5, ChronoUnit.HOURS);
        long tripId = tripService.createTrip("SK-CAN-" + System.nanoTime(), "ORD", "ATL", orig, 12, new BigDecimal("210.00"));
        Booking b = bookingService.createBooking(tripId, u.fullName(), u.phone(), 1, u.id());

        tripService.updateStatus(tripId, TripStatus.CANCELLED, null, "Storm");

        assertTrue(tripRepository.findUpcoming(null, Instant.now(clock)).stream().noneMatch(t -> t.id() == tripId));
        assertThrows(IllegalArgumentException.class, () -> bookingService.createBooking(tripId, "Walk", "9300000099", 2));
        assertThrows(IllegalArgumentException.class, () -> bookingService.checkInForUser(b.id(), u.id()));

        // Owner can still cancel their booking
        bookingService.cancelBookingForUser(b.id(), u.id());
    }
}
