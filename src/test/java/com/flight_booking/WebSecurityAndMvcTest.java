package com.flight_booking;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.flight_booking.model.AppUser;
import com.flight_booking.model.Booking;
import com.flight_booking.model.BookingStatus;
import com.flight_booking.repository.BookingRepository;
import com.flight_booking.service.BookingService;
import com.flight_booking.service.TripService;
import com.flight_booking.service.UserService;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

@SpringBootTest
class WebSecurityAndMvcTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private TripService tripService;

    @Autowired
    private BookingService bookingService;

    @Autowired
    private BookingRepository bookingRepository;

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
    void anonymousRedirectsToRespectiveLoginPages() throws Exception {
        mockMvc.perform(get("/admin/flights/1/manifest"))
            .andExpect(status().is3xxRedirection())
            .andExpect(redirectedUrl("/admin/login"));

        mockMvc.perform(get("/admin/dashboard"))
            .andExpect(status().is3xxRedirection())
            .andExpect(redirectedUrl("/admin/login"));

        mockMvc.perform(get("/passenger/home"))
            .andExpect(status().is3xxRedirection())
            .andExpect(redirectedUrl("/passenger/login"));
    }

    @Test
    void roleSeparationReturns403AcrossPortals() throws Exception {
        mockMvc.perform(get("/admin/flights").with(user("passenger").roles("PASSENGER")))
            .andExpect(status().isForbidden());

        mockMvc.perform(get("/admin/flights/1/manifest").with(user("passenger").roles("PASSENGER")))
            .andExpect(status().isForbidden());

        mockMvc.perform(get("/passenger/home").with(user("admin").roles("ADMIN")))
            .andExpect(status().isForbidden());
    }

    @Test
    void portalLoginRejectsWrongRoleAndAcceptsMatchingRole() throws Exception {
        mockMvc.perform(post("/admin/login")
                .with(csrf())
                .param("username", "passenger")
                .param("password", "passenger123"))
            .andExpect(status().is3xxRedirection())
            .andExpect(redirectedUrl("/admin/login?portalError=true"));

        mockMvc.perform(post("/passenger/login")
                .with(csrf())
                .param("username", "admin")
                .param("password", "admin123"))
            .andExpect(status().is3xxRedirection())
            .andExpect(redirectedUrl("/passenger/login?portalError=true"));

        mockMvc.perform(post("/admin/login")
                .with(csrf())
                .param("username", "admin")
                .param("password", "admin123"))
            .andExpect(status().is3xxRedirection())
            .andExpect(redirectedUrl("/admin/dashboard"));

        mockMvc.perform(post("/passenger/login")
                .with(csrf())
                .param("username", "passenger")
                .param("password", "passenger123"))
            .andExpect(status().is3xxRedirection())
            .andExpect(redirectedUrl("/passenger/home"));
    }

    @Test
    void passengerRegistrationSuccessDuplicateAndWeakPassword() throws Exception {
        String uniqueUser = "pax_" + System.nanoTime();

        mockMvc.perform(post("/passenger/register")
                .with(csrf())
                .param("fullName", "Maya Lin")
                .param("phone", "9876501234")
                .param("username", uniqueUser)
                .param("password", "secret1234")
                .param("confirmPassword", "secret1234"))
            .andExpect(status().is3xxRedirection())
            .andExpect(redirectedUrl("/passenger/login"));

        mockMvc.perform(post("/passenger/register")
                .with(csrf())
                .param("fullName", "Maya Lin")
                .param("phone", "9876501234")
                .param("username", uniqueUser)
                .param("password", "secret1234")
                .param("confirmPassword", "secret1234"))
            .andExpect(status().isOk())
            .andExpect(content().string(containsString("already taken")));

        mockMvc.perform(post("/passenger/register")
                .with(csrf())
                .param("fullName", "Weak User")
                .param("phone", "9876501234")
                .param("username", "weak_" + System.nanoTime())
                .param("password", "short")
                .param("confirmPassword", "short"))
            .andExpect(status().isOk())
            .andExpect(content().string(containsString("at least 8 characters")));
    }

    @Test
    void passengerOwnershipEnforcedAndSelfCheckInAndCancelWork() throws Exception {
        String userA = "paxa_" + System.nanoTime();
        String userB = "paxb_" + System.nanoTime();
        AppUser paxA = userService.registerPassenger("Pax A", "9111111111", userA, "password123", "password123");
        userService.registerPassenger("Pax B", "9222222222", userB, "password123", "password123");

        long tripId = tripService.createTrip(
            "SK-PAX-" + System.nanoTime(),
            "JFK",
            "LHR",
            Instant.now(clock).plus(4, ChronoUnit.HOURS),
            12,
            new BigDecimal("499.00")
        );

        mockMvc.perform(post("/passenger/book/" + tripId)
                .with(user(userA).roles("PASSENGER"))
                .with(csrf())
                .param("tripId", String.valueOf(tripId))
                .param("passenger", "Pax A")
                .param("phone", "9111111111")
                .param("seat", "3"))
            .andExpect(status().is3xxRedirection())
            .andExpect(redirectedUrlPattern("/passenger/bookings/*"));

        var bookingsA = bookingService.listBookingsForUser(paxA.id());
        assertEquals(1, bookingsA.size());
        long bookingId = bookingsA.getFirst().id();
        Booking raw = bookingRepository.findById(bookingId).orElseThrow();
        assertNotNull(raw.userId());
        assertEquals(paxA.id(), raw.userId());

        // Passenger B cannot view, check in, cancel, or print Passenger A's booking (404)
        mockMvc.perform(get("/passenger/bookings/" + bookingId).with(user(userB).roles("PASSENGER")))
            .andExpect(status().isNotFound());
        mockMvc.perform(post("/passenger/bookings/" + bookingId + "/checkin").with(user(userB).roles("PASSENGER")).with(csrf()))
            .andExpect(status().isNotFound());
        mockMvc.perform(post("/passenger/bookings/" + bookingId + "/cancel").with(user(userB).roles("PASSENGER")).with(csrf()))
            .andExpect(status().isNotFound());
        mockMvc.perform(get("/passenger/bookings/" + bookingId + "/boarding-pass").with(user(userB).roles("PASSENGER")))
            .andExpect(status().isNotFound());

        // Passenger A can check in and cancel their own booking
        mockMvc.perform(post("/passenger/bookings/" + bookingId + "/checkin").with(user(userA).roles("PASSENGER")).with(csrf()))
            .andExpect(status().is3xxRedirection())
            .andExpect(redirectedUrl("/passenger/bookings/" + bookingId));
        assertEquals(BookingStatus.CHECKED_IN, bookingService.getBookingView(bookingId).status());

        mockMvc.perform(post("/passenger/bookings/" + bookingId + "/cancel").with(user(userA).roles("PASSENGER")).with(csrf()))
            .andExpect(status().is3xxRedirection())
            .andExpect(redirectedUrl("/passenger/bookings/" + bookingId));
        assertEquals(BookingStatus.CANCELLED, bookingService.getBookingView(bookingId).status());
    }

    @Test
    void manifestAndDashboardAndAdminBookingWork() throws Exception {
        long tripId = tripService.createTrip(
            "SK-MVC-1",
            "JFK",
            "SFO",
            Instant.now(clock).plus(10, ChronoUnit.HOURS),
            18,
            new BigDecimal("410.00")
        );
        Booking b = bookingService.createBooking(tripId, "Ada Lovelace", "7778889990", 3);

        mockMvc.perform(get("/admin/dashboard").with(user("admin").roles("ADMIN")))
            .andExpect(status().isOk())
            .andExpect(content().string(containsString("Operations Dashboard")))
            .andExpect(content().string(containsString("Next Departure")));

        mockMvc.perform(get("/admin/flights/" + tripId + "/manifest").with(user("admin").roles("ADMIN")))
            .andExpect(status().isOk())
            .andExpect(content().string(containsString("Ada Lovelace")))
            .andExpect(content().string(containsString(b.reference())))
            .andExpect(content().string(containsString("1C")));

        mockMvc.perform(post("/admin/bookings")
                .with(user("admin").roles("ADMIN"))
                .with(csrf())
                .param("tripId", String.valueOf(tripId))
                .param("passenger", "Katherine Johnson")
                .param("phone", "9090909090")
                .param("seat", "6"))
            .andExpect(status().is3xxRedirection())
            .andExpect(redirectedUrlPattern("/admin/bookings/*"));
    }

    @Test
    void publicPnrTrackAndLandingAndAssetsWork() throws Exception {
        long tripId = tripService.createTrip(
            "SK-TRK-1",
            "LAX",
            "SEA",
            Instant.now(clock).plus(8, ChronoUnit.HOURS),
            12,
            new BigDecimal("180.00")
        );
        Booking b = bookingService.createBooking(tripId, "Alan Turing", "8887776665", 1);

        mockMvc.perform(get("/"))
            .andExpect(status().isOk())
            .andExpect(content().string(containsString("Book. Check in. Board.")))
            .andExpect(content().string(containsString("href=\"/passenger/login\"")))
            .andExpect(content().string(containsString("href=\"/admin/login\"")));

        mockMvc.perform(get("/track"))
            .andExpect(status().isOk())
            .andExpect(content().string(containsString("PNR Status Tracker")));

        mockMvc.perform(post("/track")
                .with(csrf())
                .param("reference", b.reference())
                .param("phone", "8887776665"))
            .andExpect(status().isOk())
            .andExpect(content().string(containsString("Alan Turing")))
            .andExpect(content().string(containsString("1A")));

        mockMvc.perform(post("/track")
                .with(csrf())
                .param("reference", "BADPNR99")
                .param("phone", "8887776665"))
            .andExpect(status().isOk())
            .andExpect(content().string(containsString("No booking found")));

        mockMvc.perform(get("/css/app.css")).andExpect(status().isOk());
        mockMvc.perform(get("/css/landing.css")).andExpect(status().isOk());
        mockMvc.perform(get("/js/ui.js")).andExpect(status().isOk());
        mockMvc.perform(get("/js/landing.js")).andExpect(status().isOk());
        mockMvc.perform(get("/img/cloud-a.svg")).andExpect(status().isOk());
    }

    @Test
    void flightsPageRendersContentExactlyOnce() throws Exception {
        String html = mockMvc.perform(get("/admin/flights").with(user("admin").roles("ADMIN")))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();

        assertEquals(1, countOccurrences(html, "Add New Flight"));
        assertEquals(1, countOccurrences(html, "Search Flights"));
    }

    private int countOccurrences(String text, String token) {
        int count = 0;
        int idx = 0;
        while ((idx = text.indexOf(token, idx)) != -1) {
            count++;
            idx += token.length();
        }
        return count;
    }
}
