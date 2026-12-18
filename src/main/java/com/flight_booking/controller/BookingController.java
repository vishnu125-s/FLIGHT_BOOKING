package com.flight_booking.controller;

import com.flight_booking.model.BoardingPass;
import com.flight_booking.model.BoardingPassStatus;
import com.flight_booking.model.BookingStatus;
import com.flight_booking.model.BookingView;
import com.flight_booking.model.CheckInState;
import com.flight_booking.service.BoardingPassService;
import com.flight_booking.service.BookingService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin/bookings")
public class BookingController {

    private final BookingService bookingService;
    private final BoardingPassService boardingPassService;

    public BookingController(
        BookingService bookingService,
        BoardingPassService boardingPassService
    ) {
        this.bookingService = bookingService;
        this.boardingPassService = boardingPassService;
    }

    @GetMapping
    public String list(
        @RequestParam(name = "q", required = false) String query,
        @RequestParam(name = "status", required = false) String status,
        Model model
    ) {
        model.addAttribute("bookings", bookingService.listBookings(query, status));
        model.addAttribute("statuses", BookingStatus.values());
        model.addAttribute("q", query != null ? query : "");
        model.addAttribute("statusFilter", status != null ? status : "");
        return "bookings";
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
}
