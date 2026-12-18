package com.flight_booking;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.flight_booking.model.AppUser;
import com.flight_booking.model.BoardingPass;
import com.flight_booking.model.BoardingPassStatus;
import com.flight_booking.model.Booking;
import com.flight_booking.model.ScanResult;
import com.flight_booking.model.TripStatus;
import com.flight_booking.repository.BoardingPassRepository;
import com.flight_booking.service.BoardingPassService;
import com.flight_booking.service.BookingService;
import com.flight_booking.service.TripService;
import com.flight_booking.service.UserService;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

@SpringBootTest
class QrBoardingPassTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private TripService tripService;

    @Autowired
    private BookingService bookingService;

    @Autowired
    private BoardingPassService boardingPassService;

    @Autowired
    private BoardingPassRepository boardingPassRepository;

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
    void tokenHasNoPersonalDataAndIssuedOncePerBooking() {
        String uName = "qr_u_" + System.nanoTime();
        AppUser u = userService.registerPassenger("Secret Passenger", "9444555666", uName, "password123", "password123");
        long tripId = tripService.createTrip("SK-QR1", "JFK", "LHR", Instant.now(clock).plus(4, ChronoUnit.HOURS), 12, new BigDecimal("350.00"));
        Booking b = bookingService.createBooking(tripId, u.fullName(), u.phone(), 1, u.id());

        bookingService.checkInForUser(b.id(), u.id());

        BoardingPass pass1 = boardingPassService.getOrIssueForOwner(b.id(), u.id()).orElseThrow();
        BoardingPass pass2 = boardingPassService.issueIfCheckedIn(b.id());
        assertEquals(pass1.id(), pass2.id());
        assertEquals(pass1.token(), pass2.token());

        String payload = boardingPassService.qrPayload(pass1);
        assertTrue(payload.startsWith("SKY1."));
        assertFalse(payload.contains("Secret"));
        assertFalse(payload.contains("9444555666"));
        assertFalse(payload.contains(b.reference()));
    }

    @Test
    void validScanBoardsOnceAndRejectsSecondAndInvalidCases() throws Exception {
        String uName = "qr_scan_" + System.nanoTime();
        String otherName = "qr_other_" + System.nanoTime();
        AppUser u = userService.registerPassenger("Scanner Pax", "9555666777", uName, "password123", "password123");
        userService.registerPassenger("Other Pax", "9555666778", otherName, "password123", "password123");

        long trip1 = tripService.createTrip("SK-SCN1", "BOS", "MIA", Instant.now(clock).plus(5, ChronoUnit.HOURS), 12, new BigDecimal("220.00"));
        long trip2 = tripService.createTrip("SK-SCN2", "SFO", "ORD", Instant.now(clock).plus(6, ChronoUnit.HOURS), 12, new BigDecimal("240.00"));

        Booking b = bookingService.createBooking(trip1, u.fullName(), u.phone(), 2, u.id());
        bookingService.checkInForUser(b.id(), u.id());
        BoardingPass pass = boardingPassRepository.findByBookingId(b.id()).orElseThrow();
        String payload = boardingPassService.qrPayload(pass);

        // Ownership 404 for another passenger
        mockMvc.perform(get("/passenger/bookings/" + b.id() + "/boarding-pass").with(user(otherName).roles("PASSENGER")))
            .andExpect(status().isNotFound());
        mockMvc.perform(get("/passenger/bookings/" + b.id() + "/qr.png").with(user(otherName).roles("PASSENGER")))
            .andExpect(status().isNotFound());

        // Owner can download QR PNG
        mockMvc.perform(get("/passenger/bookings/" + b.id() + "/qr.png").with(user(uName).roles("PASSENGER")))
            .andExpect(status().isOk())
            .andExpect(content().contentType(MediaType.IMAGE_PNG));

        // Invalid format & not found
        assertEquals("INVALID_FORMAT", boardingPassService.verifyAndBoard("BAD_TOKEN", trip1, "admin").reason());
        assertEquals("NOT_FOUND", boardingPassService.verifyAndBoard("SKY1.nonexistenttokenvalue12345", trip1, "admin").reason());

        // Wrong flight
        assertEquals("WRONG_FLIGHT", boardingPassService.verifyAndBoard(payload, trip2, "admin").reason());

        // Valid scan via MockMvc
        mockMvc.perform(post("/admin/boarding/verify")
                .with(user("admin").roles("ADMIN"))
                .with(csrf())
                .param("tripId", String.valueOf(trip1))
                .param("token", payload))
            .andExpect(status().isOk())
            .andExpect(content().string(containsString("ACCEPTED")))
            .andExpect(content().string(containsString("Scanner Pax")));

        // Second scan rejected as ALREADY_BOARDED
        ScanResult second = boardingPassService.verifyAndBoard(payload, trip1, "admin");
        assertFalse(second.accepted());
        assertEquals("ALREADY_BOARDED", second.reason());
        assertNotNull(second.boardedAt());

        // Cancelled booking rejected
        Booking bCan = bookingService.createBooking(trip1, "Cancel Pax", "9555666779", 3);
        bookingService.checkIn(bCan.id());
        BoardingPass pCan = boardingPassRepository.findByBookingId(bCan.id()).orElseThrow();
        bookingService.cancelBooking(bCan.id());
        assertEquals(BoardingPassStatus.VOID, boardingPassRepository.findByBookingId(bCan.id()).orElseThrow().status());
        assertEquals("BOOKING_CANCELLED", boardingPassService.verifyAndBoard(boardingPassService.qrPayload(pCan), trip1, "admin").reason());

        // Cancelled flight voids passes & rejects scan
        Booking bFlt = bookingService.createBooking(trip2, "Flt Pax", "9555666780", 1);
        bookingService.checkIn(bFlt.id());
        BoardingPass pFlt = boardingPassRepository.findByBookingId(bFlt.id()).orElseThrow();
        tripService.updateStatus(trip2, TripStatus.CANCELLED, null, "Maintenance");
        assertEquals(BoardingPassStatus.VOID, boardingPassRepository.findByBookingId(bFlt.id()).orElseThrow().status());
        assertEquals("FLIGHT_CANCELLED", boardingPassService.verifyAndBoard(boardingPassService.qrPayload(pFlt), trip2, "admin").reason());
    }

    @Test
    void concurrentScansOfSameTokenAcceptExactlyOne() throws Exception {
        long tripId = tripService.createTrip("SK-RACE-QR", "DEN", "ATL", Instant.now(clock).plus(4, ChronoUnit.HOURS), 12, new BigDecimal("260.00"));
        Booking b = bookingService.createBooking(tripId, "Race Pax", "9666777888", 1);
        bookingService.checkIn(b.id());
        BoardingPass pass = boardingPassRepository.findByBookingId(b.id()).orElseThrow();
        String payload = boardingPassService.qrPayload(pass);

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Callable<Boolean> scanTask = () -> {
                ready.countDown();
                start.await();
                return boardingPassService.verifyAndBoard(payload, tripId, "gate-agent").accepted();
            };
            List<Future<Boolean>> results = new ArrayList<>();
            results.add(pool.submit(scanTask));
            results.add(pool.submit(scanTask));
            ready.await();
            start.countDown();

            int acceptedCount = 0;
            for (Future<Boolean> f : results) {
                if (Boolean.TRUE.equals(f.get())) {
                    acceptedCount++;
                }
            }
            assertEquals(1, acceptedCount);
        } finally {
            pool.shutdownNow();
        }
    }
}
