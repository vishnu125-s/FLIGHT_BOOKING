package com.flight_booking.controller;

import com.flight_booking.model.AppUser;
import com.flight_booking.model.BoardingPass;
import com.flight_booking.model.BoardingPassStatus;
import com.flight_booking.model.Booking;
import com.flight_booking.model.BookingStatus;
import com.flight_booking.model.BookingView;
import com.flight_booking.model.CheckInState;
import com.flight_booking.model.Trip;
import com.flight_booking.model.WaitlistEntry;
import com.flight_booking.service.BoardingPassService;
import com.flight_booking.service.BookingRules;
import com.flight_booking.service.BookingService;
import com.flight_booking.service.NotificationService;
import com.flight_booking.service.ResourceNotFoundException;
import com.flight_booking.service.TripService;
import com.flight_booking.service.UserService;
import com.flight_booking.service.WaitlistService;
import jakarta.validation.Valid;
import java.security.Principal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/passenger")
public class PassengerController {

    private final UserService userService;
    private final TripService tripService;
    private final BookingService bookingService;
    private final NotificationService notificationService;
    private final BoardingPassService boardingPassService;
    private final WaitlistService waitlistService;

    public PassengerController(
        UserService userService,
        TripService tripService,
        BookingService bookingService,
        NotificationService notificationService,
        BoardingPassService boardingPassService,
        WaitlistService waitlistService
    ) {
        this.userService = userService;
        this.tripService = tripService;
        this.bookingService = bookingService;
        this.notificationService = notificationService;
        this.boardingPassService = boardingPassService;
        this.waitlistService = waitlistService;
    }

    @GetMapping("/register")
    public String registerForm(Model model) {
        if (!model.containsAttribute("registerForm")) {
            model.addAttribute("registerForm", new RegisterForm());
        }
        return "passenger-register";
    }

    @PostMapping("/register")
    public String register(
        @Valid @ModelAttribute("registerForm") RegisterForm form,
        BindingResult bindingResult,
        Model model,
        RedirectAttributes redirectAttributes
    ) {
        if (bindingResult.hasErrors()) {
            model.addAttribute("error", "Please correct the highlighted registration fields.");
            return "passenger-register";
        }
        try {
            userService.registerPassenger(
                form.getFullName(),
                form.getPhone(),
                form.getUsername(),
                form.getPassword(),
                form.getConfirmPassword()
            );
            redirectAttributes.addFlashAttribute("success", "Account created! Sign in with your new credentials.");
            return "redirect:/passenger/login";
        } catch (IllegalArgumentException ex) {
            model.addAttribute("error", ex.getMessage());
            return "passenger-register";
        }
    }

    @GetMapping("/home")
    public String home(Principal principal, Model model) {
        AppUser user = userService.getByUsername(principal.getName());
        List<BookingView> bookings = bookingService.listBookingsForUser(user.id());
        model.addAttribute("activePage", "home");
        model.addAttribute("bookings", bookings);
        return "passenger-home";
    }

    @GetMapping("/flights")
    public String flights(@RequestParam(name = "q", required = false) String query, Model model) {
        waitlistService.expireOverdueOffers();
        List<Trip> flights = tripService.listUpcomingTrips(query);
        Map<Long, Integer> availableMap = new HashMap<>();
        for (Trip trip : flights) {
            availableMap.put(trip.id(), bookingService.availableSeats(trip));
        }
        model.addAttribute("activePage", "flights");
        model.addAttribute("flights", flights);
        model.addAttribute("availableMap", availableMap);
        model.addAttribute("q", query != null ? query : "");
        return "passenger-flights";
    }

    @GetMapping("/book/{tripId}")
    public String bookForm(@PathVariable long tripId, Principal principal, Model model, RedirectAttributes redirectAttributes) {
        try {
            AppUser user = userService.getByUsername(principal.getName());
            Trip trip = tripService.getTrip(tripId);
            if (trip.isCancelled()) {
                redirectAttributes.addFlashAttribute("error", "This flight has been cancelled and is not accepting bookings.");
                return "redirect:/passenger/flights";
            }
            if (tripService.isDeparted(trip)) {
                redirectAttributes.addFlashAttribute("error", "Booking is closed because this flight has already departed.");
                return "redirect:/passenger/flights";
            }
            BookingForm form = new BookingForm();
            form.setTripId(trip.id());
            form.setPassenger(user.fullName());
            form.setPhone(user.phone());
            form.setSeat(0);
            populateBookModel(model, trip);
            model.addAttribute("bookingForm", form);
            return "passenger-book";
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
            return "redirect:/passenger/flights";
        }
    }

    @PostMapping("/book/{tripId}")
    public String bookSubmit(
        @PathVariable long tripId,
        @Valid @ModelAttribute("bookingForm") BookingForm form,
        BindingResult bindingResult,
        Principal principal,
        Model model,
        RedirectAttributes redirectAttributes
    ) {
        AppUser user = userService.getByUsername(principal.getName());
        Trip trip = tripService.getTrip(tripId);
        form.setTripId(tripId);
        if (form.getSeat() == null) {
            form.setSeat(0);
        }
        if (bindingResult.hasErrors()) {
            populateBookModel(model, trip);
            model.addAttribute("error", "Please fix the highlighted booking fields.");
            return "passenger-book";
        }
        try {
            Booking created = bookingService.createBooking(
                tripId,
                form.getPassenger(),
                form.getPhone(),
                form.getSeat(),
                user.id()
            );
            redirectAttributes.addFlashAttribute(
                "success",
                "Booking confirmed! PNR: " + created.reference() + " | Seat: " + BookingRules.seatLabel(created.seat())
            );
            return "redirect:/passenger/bookings/" + created.id();
        } catch (IllegalArgumentException ex) {
            populateBookModel(model, trip);
            model.addAttribute("error", ex.getMessage());
            return "passenger-book";
        }
    }

    @GetMapping("/bookings/{id}")
    public String bookingDetail(@PathVariable long id, Principal principal, Model model) {
        AppUser user = userService.getByUsername(principal.getName());
        BookingView booking = bookingService.getBookingViewForUser(id, user.id());
        CheckInState checkInState = bookingService.checkInStateFor(booking.effectiveDepartAt());
        model.addAttribute("activePage", "home");
        model.addAttribute("booking", booking);
        model.addAttribute("checkInState", checkInState);
        model.addAttribute("opensHours", bookingService.getCheckInOpensHours());
        model.addAttribute("closesHours", bookingService.getCheckInClosesHours());
        return "passenger-booking-detail";
    }

    @GetMapping("/notifications")
    public String notifications(Principal principal, Model model) {
        AppUser user = userService.getByUsername(principal.getName());
        model.addAttribute("activePage", "notifications");
        model.addAttribute("notifications", notificationService.listForUser(user.id()));
        return "passenger-notifications";
    }

    @PostMapping("/notifications/{id}/read")
    public String markNotificationRead(@PathVariable long id, Principal principal) {
        AppUser user = userService.getByUsername(principal.getName());
        notificationService.markRead(id, user.id());
        return "redirect:/passenger/notifications";
    }

    @PostMapping("/notifications/read-all")
    public String markAllNotificationsRead(Principal principal, RedirectAttributes redirectAttributes) {
        AppUser user = userService.getByUsername(principal.getName());
        notificationService.markAllRead(user.id());
        redirectAttributes.addFlashAttribute("success", "All notifications marked as read.");
        return "redirect:/passenger/notifications";
    }

    @PostMapping("/bookings/{id}/checkin")
    public String checkIn(@PathVariable long id, Principal principal, RedirectAttributes redirectAttributes) {
        AppUser user = userService.getByUsername(principal.getName());
        try {
            bookingService.checkInForUser(id, user.id());
            redirectAttributes.addFlashAttribute("success", "Checked in successfully.");
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/passenger/bookings/" + id;
    }

    @PostMapping("/bookings/{id}/cancel")
    public String cancel(@PathVariable long id, Principal principal, RedirectAttributes redirectAttributes) {
        AppUser user = userService.getByUsername(principal.getName());
        try {
            bookingService.cancelBookingForUser(id, user.id());
            redirectAttributes.addFlashAttribute("success", "Booking cancelled and seat released. (No refund issued.)");
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/passenger/bookings/" + id;
    }

    @GetMapping("/bookings/{id}/boarding-pass")
    public String boardingPass(@PathVariable long id, Principal principal, Model model, RedirectAttributes redirectAttributes) {
        AppUser user = userService.getByUsername(principal.getName());
        BookingView booking = bookingService.getBookingViewForUser(id, user.id());
        if (booking.status() == BookingStatus.CANCELLED) {
            redirectAttributes.addFlashAttribute("error", "Boarding record is unavailable for cancelled bookings.");
            return "redirect:/passenger/bookings/" + id;
        }
        BoardingPass pass = boardingPassService.getOrIssueForOwner(id, user.id()).orElse(null);
        String qrSvg = (pass != null && pass.status() != BoardingPassStatus.VOID)
            ? boardingPassService.renderQrSvg(boardingPassService.qrPayload(pass), 160)
            : null;
        model.addAttribute("booking", booking);
        model.addAttribute("boardingPass", pass);
        model.addAttribute("qrSvg", qrSvg);
        model.addAttribute("qrPngUrl", "/passenger/bookings/" + id + "/qr.png");
        model.addAttribute("backUrl", "/passenger/bookings/" + id);
        return "boarding-pass";
    }

    @GetMapping("/bookings/{id}/qr.png")
    public ResponseEntity<byte[]> downloadQrPng(@PathVariable long id, Principal principal) {
        AppUser user = userService.getByUsername(principal.getName());
        BoardingPass pass = boardingPassService.getOrIssueForOwner(id, user.id())
            .orElseThrow(() -> new ResourceNotFoundException("QR boarding pass not available."));
        if (pass.status() == BoardingPassStatus.VOID) {
            throw new ResourceNotFoundException("Boarding pass has been voided.");
        }
        byte[] png = boardingPassService.renderQrPng(boardingPassService.qrPayload(pass), 300);
        return ResponseEntity.ok()
            .contentType(MediaType.IMAGE_PNG)
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"boarding-qr-" + id + ".png\"")
            .body(png);
    }

    private void populateBookModel(Model model, Trip trip) {
        populateBookModel(model, trip, "/passenger/book/" + trip.id());
    }

    private void populateBookModel(Model model, Trip trip, String formAction) {
        model.addAttribute("activePage", "flights");
        model.addAttribute("trip", trip);
        model.addAttribute("formAction", formAction);
        model.addAttribute("seatRows", bookingService.buildSeatRows(trip));
        model.addAttribute("availableSeats", bookingService.availableSeats(trip));
        model.addAttribute("heldByWaitlist", bookingService.heldByWaitlist(trip.id()));
    }

    @GetMapping("/waitlist")
    public String waitlist(Principal principal, Model model) {
        AppUser user = userService.getByUsername(principal.getName());
        model.addAttribute("activePage", "waitlist");
        model.addAttribute("entries", waitlistService.listForUser(user.id()));
        return "passenger-waitlist";
    }

    @PostMapping("/waitlist/join/{tripId}")
    public String joinWaitlist(@PathVariable long tripId, Principal principal, RedirectAttributes redirectAttributes) {
        AppUser user = userService.getByUsername(principal.getName());
        try {
            waitlistService.join(tripId, user);
            redirectAttributes.addFlashAttribute("success", "Added to the waiting list.");
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/passenger/waitlist";
    }

    @GetMapping("/waitlist/{id}/accept")
    public String acceptOfferForm(@PathVariable long id, Principal principal, Model model, RedirectAttributes redirectAttributes) {
        AppUser user = userService.getByUsername(principal.getName());
        try {
            WaitlistEntry offer = waitlistService.getOfferForUser(id, user.id());
            Trip trip = tripService.getTrip(offer.tripId());
            BookingForm form = new BookingForm();
            form.setTripId(trip.id());
            form.setPassenger(offer.passengerName());
            form.setPhone(offer.phone());
            form.setSeat(0);
            populateBookModel(model, trip, "/passenger/waitlist/" + id + "/accept");
            model.addAttribute("bookingForm", form);
            return "passenger-book";
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
            return "redirect:/passenger/waitlist";
        }
    }

    @PostMapping("/waitlist/{id}/accept")
    public String acceptOfferSubmit(
        @PathVariable long id,
        @Valid @ModelAttribute("bookingForm") BookingForm form,
        BindingResult bindingResult,
        Principal principal,
        Model model,
        RedirectAttributes redirectAttributes
    ) {
        AppUser user = userService.getByUsername(principal.getName());
        WaitlistEntry offer = waitlistService.getOfferForUser(id, user.id());
        Trip trip = tripService.getTrip(offer.tripId());
        form.setTripId(trip.id());
        if (form.getSeat() == null) {
            form.setSeat(0);
        }
        if (bindingResult.hasErrors()) {
            populateBookModel(model, trip, "/passenger/waitlist/" + id + "/accept");
            model.addAttribute("error", "Please fix the highlighted booking fields.");
            return "passenger-book";
        }
        try {
            Booking created = bookingService.acceptWaitlistOffer(
                id,
                user.id(),
                form.getPassenger(),
                form.getPhone(),
                form.getSeat()
            );
            redirectAttributes.addFlashAttribute(
                "success",
                "Waitlist offer confirmed! PNR: " + created.reference() + " | Seat: " + BookingRules.seatLabel(created.seat())
            );
            return "redirect:/passenger/bookings/" + created.id();
        } catch (IllegalArgumentException ex) {
            populateBookModel(model, trip, "/passenger/waitlist/" + id + "/accept");
            model.addAttribute("error", ex.getMessage());
            return "passenger-book";
        }
    }

    @PostMapping("/waitlist/{id}/decline")
    public String declineOffer(@PathVariable long id, Principal principal, RedirectAttributes redirectAttributes) {
        AppUser user = userService.getByUsername(principal.getName());
        try {
            waitlistService.decline(id, user.id());
            redirectAttributes.addFlashAttribute("success", "Offer declined. Next passenger in line has been notified.");
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/passenger/waitlist";
    }

    @PostMapping("/waitlist/{id}/leave")
    public String leaveWaitlist(@PathVariable long id, Principal principal, RedirectAttributes redirectAttributes) {
        AppUser user = userService.getByUsername(principal.getName());
        try {
            waitlistService.leave(id, user.id());
            redirectAttributes.addFlashAttribute("success", "Removed from the waiting list.");
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/passenger/waitlist";
    }
}
