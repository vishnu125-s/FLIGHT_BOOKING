package com.flight_booking.controller;

import com.flight_booking.service.BookingService;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class AuthController {

    private final BookingService bookingService;

    public AuthController(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    @GetMapping("/")
    public String landing(Model model, Authentication authentication) {
        boolean isAdmin = authentication != null && authentication.getAuthorities().stream()
            .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
        boolean isPassenger = authentication != null && authentication.getAuthorities().stream()
            .anyMatch(a -> "ROLE_PASSENGER".equals(a.getAuthority()));

        model.addAttribute("stats", bookingService.getDashboardStats());
        model.addAttribute("trackForm", new TrackForm());
        model.addAttribute("isAdmin", isAdmin);
        model.addAttribute("isPassenger", isPassenger);
        return "landing";
    }

    @GetMapping("/admin/login")
    public String adminLogin() {
        return "admin-login";
    }

    @GetMapping("/passenger/login")
    public String passengerLogin() {
        return "passenger-login";
    }

    @GetMapping("/access-denied")
    public String accessDenied(HttpServletResponse response) {
        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        return "error/403";
    }
}
