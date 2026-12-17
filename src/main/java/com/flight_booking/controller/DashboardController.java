package com.flight_booking.controller;

import com.flight_booking.model.Trip;
import com.flight_booking.service.BookingService;
import com.flight_booking.service.TripService;
import java.time.Clock;
import java.time.Instant;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class DashboardController {

    private final BookingService bookingService;
    private final TripService tripService;
    private final Clock clock;

    public DashboardController(BookingService bookingService, TripService tripService, Clock clock) {
        this.bookingService = bookingService;
        this.tripService = tripService;
        this.clock = clock;
    }

    @GetMapping("/admin/dashboard")
    public String dashboard(Model model) {
        Instant now = Instant.now(clock);
        Trip nextFlight = tripService.listTrips(null).stream()
            .filter(t -> t.departAt().isAfter(now))
            .findFirst()
            .orElse(null);

        model.addAttribute("activePage", "dashboard");
        model.addAttribute("stats", bookingService.getDashboardStats());
        model.addAttribute("recentBookings", bookingService.recentBookings(6));
        model.addAttribute("nextFlight", nextFlight);
        return "dashboard";
    }
}
