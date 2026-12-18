package com.flight_booking.controller;

import com.flight_booking.model.BookingView;
import com.flight_booking.model.CheckInState;
import com.flight_booking.service.BookingService;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
@RequestMapping("/track")
public class TrackController {

    private final BookingService bookingService;

    public TrackController(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    @GetMapping
    public String showForm(Model model) {
        model.addAttribute("trackForm", new TrackForm());
        return "track";
    }

    @PostMapping
    public String search(
        @Valid @ModelAttribute("trackForm") TrackForm form,
        BindingResult bindingResult,
        Model model
    ) {
        if (bindingResult.hasErrors()) {
            model.addAttribute("error", "Both PNR reference and mobile number are required.");
            return "track";
        }
        try {
            BookingView booking = bookingService.trackBooking(form.getReference(), form.getPhone());
            CheckInState checkInState = bookingService.checkInStateFor(booking.effectiveDepartAt());
            model.addAttribute("booking", booking);
            model.addAttribute("checkInState", checkInState);
            return "track";
        } catch (IllegalArgumentException ex) {
            model.addAttribute("error", ex.getMessage());
            return "track";
        }
    }
}
