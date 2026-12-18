package com.flight_booking.controller;

import com.flight_booking.model.BoardingPass;
import com.flight_booking.model.BoardingPassStatus;
import com.flight_booking.model.Booking;
import com.flight_booking.model.BookingStatus;
import com.flight_booking.model.BookingView;
import com.flight_booking.model.CheckInState;
import com.flight_booking.model.Trip;
import com.flight_booking.service.BoardingPassService;
import com.flight_booking.service.BookingRules;
import com.flight_booking.service.BookingService;
import com.flight_booking.service.TripService;
import jakarta.validation.Valid;
import java.util.List;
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
@RequestMapping("/admin/bookings")
public class BookingController {

    private final BookingService bookingService;
    private final TripService tripService;
    private final BoardingPassService boardingPassService;

    public BookingController(
        BookingService bookingService,
        TripService tripService,
        BoardingPassService boardingPassService
    ) {
        this.bookingService = bookingService;
        this.tripService = tripService;
        this.boardingPassService = boardingPassService;
    }

    @GetMapping
    public String list(
        @RequestParam(name = "q", required = false) String query,
        @RequestParam(name = "status", required = false) String status,
        @RequestParam(name = "tripId", required = false) Long tripId,
        Model model
    ) {
        List<Trip> flights = tripService.listUpcomingTrips(null);
        Trip selectedTrip = resolveSelectedTrip(flights, tripId);
        BookingForm form = new BookingForm();
        if (selectedTrip != null) {
            form.setTripId(selectedTrip.id());
        }
        form.setSeat(0);
        model.addAttribute("bookingForm", form);
        populateBookingsModel(model, flights, selectedTrip, query, status);
        return "bookings";
    }

    @PostMapping
    public String create(
        @Valid @ModelAttribute("bookingForm") BookingForm form,
        BindingResult bindingResult,
        @RequestParam(name = "q", required = false) String query,
        @RequestParam(name = "status", required = false) String status,
        Model model,
        RedirectAttributes redirectAttributes
    ) {
        List<Trip> flights = tripService.listUpcomingTrips(null);
        Trip selectedTrip = resolveSelectedTrip(flights, form.getTripId());
        if (form.getSeat() == null) {
            form.setSeat(0);
        }
        if (bindingResult.hasErrors()) {
            populateBookingsModel(model, flights, selectedTrip, query, status);
            model.addAttribute("error", "Please fix the highlighted booking fields.");
            return "bookings";
        }
        try {
            Booking created = bookingService.createBooking(
                form.getTripId(),
                form.getPassenger(),
                form.getPhone(),
                form.getSeat()
            );
            redirectAttributes.addFlashAttribute(
                "success",
                "Booking confirmed! PNR: " + created.reference() + " | Seat: " + BookingRules.seatLabel(created.seat())
            );
            return "redirect:/admin/bookings/" + created.id();
        } catch (IllegalArgumentException ex) {
            populateBookingsModel(model, flights, selectedTrip, query, status);
            model.addAttribute("error", ex.getMessage());
            return "bookings";
        }
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable long id, Model model, RedirectAttributes redirectAttributes) {
        try {
            BookingView booking = bookingService.getBookingView(id);
            CheckInState checkInState = bookingService.checkInStateFor(booking.effectiveDepartAt());
            model.addAttribute("booking", booking);
            model.addAttribute("checkInState", checkInState);
            model.addAttribute("opensHours", bookingService.getCheckInOpensHours());
            model.addAttribute("closesHours", bookingService.getCheckInClosesHours());
            return "booking-detail";
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
            return "redirect:/admin/bookings";
        }
    }

    @PostMapping("/{id}/checkin")
    public String checkIn(@PathVariable long id, RedirectAttributes redirectAttributes) {
        try {
            bookingService.checkIn(id);
            redirectAttributes.addFlashAttribute("success", "Passenger checked in successfully.");
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/admin/bookings/" + id;
    }

    @PostMapping("/{id}/cancel")
    public String cancel(@PathVariable long id, RedirectAttributes redirectAttributes) {
        try {
            bookingService.cancelBooking(id);
            redirectAttributes.addFlashAttribute("success", "Booking cancelled and seat released. (No refund issued.)");
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/admin/bookings/" + id;
    }

    @GetMapping("/{id}/boarding-pass")
    public String boardingPass(@PathVariable long id, Model model, RedirectAttributes redirectAttributes) {
        try {
            BookingView booking = bookingService.getBookingView(id);
            if (booking.status() == BookingStatus.CANCELLED) {
                redirectAttributes.addFlashAttribute("error", "Boarding record is unavailable for cancelled bookings.");
                return "redirect:/admin/bookings/" + id;
            }
            BoardingPass pass = boardingPassService.getOrIssueForAdmin(id).orElse(null);
            String qrSvg = (pass != null && pass.status() != BoardingPassStatus.VOID)
                ? boardingPassService.renderQrSvg(boardingPassService.qrPayload(pass), 160)
                : null;
            model.addAttribute("booking", booking);
            model.addAttribute("boardingPass", pass);
            model.addAttribute("qrSvg", qrSvg);
            model.addAttribute("backUrl", "/admin/bookings/" + id);
            return "boarding-pass";
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
            return "redirect:/admin/bookings";
        }
    }

    private Trip resolveSelectedTrip(List<Trip> flights, Long tripId) {
        if (flights.isEmpty()) {
            return null;
        }
        if (tripId != null) {
            for (Trip t : flights) {
                if (t.id() == tripId) {
                    return t;
                }
            }
        }
        return flights.getFirst();
    }

    private void populateBookingsModel(Model model, List<Trip> flights, Trip selectedTrip, String query, String status) {
        model.addAttribute("flights", flights);
        model.addAttribute("selectedTrip", selectedTrip);
        if (selectedTrip != null) {
            model.addAttribute("seatRows", bookingService.buildSeatRows(selectedTrip));
            model.addAttribute("availableSeats", bookingService.availableSeats(selectedTrip));
            model.addAttribute("heldByWaitlist", bookingService.heldByWaitlist(selectedTrip.id()));
        } else {
            model.addAttribute("seatRows", List.of());
            model.addAttribute("availableSeats", 0);
            model.addAttribute("heldByWaitlist", 0);
        }
        model.addAttribute("bookings", bookingService.listBookings(query, status));
        model.addAttribute("statuses", BookingStatus.values());
        model.addAttribute("q", query != null ? query : "");
        model.addAttribute("statusFilter", status != null ? status : "");
    }
}
