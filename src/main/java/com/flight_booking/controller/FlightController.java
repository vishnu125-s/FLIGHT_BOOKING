package com.flight_booking.controller;

import com.flight_booking.model.BookingStatus;
import com.flight_booking.model.BookingView;
import com.flight_booking.model.Trip;
import com.flight_booking.model.TripStatus;
import com.flight_booking.service.BookingService;
import com.flight_booking.service.TripService;
import com.flight_booking.service.WaitlistService;
import jakarta.validation.Valid;
import java.time.Instant;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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
@RequestMapping("/admin/flights")
public class FlightController {

    private final TripService tripService;
    private final BookingService bookingService;
    private final WaitlistService waitlistService;

    public FlightController(TripService tripService, BookingService bookingService, WaitlistService waitlistService) {
        this.tripService = tripService;
        this.bookingService = bookingService;
        this.waitlistService = waitlistService;
    }

    @GetMapping
    public String list(
        @RequestParam(name = "q", required = false) String query,
        Model model
    ) {
        if (!model.containsAttribute("tripForm")) {
            model.addAttribute("tripForm", new TripForm());
        }
        populateFlightsModel(model, query);
        return "flights";
    }

    @PostMapping
    public String create(
        @Valid @ModelAttribute("tripForm") TripForm form,
        BindingResult bindingResult,
        @RequestParam(name = "q", required = false) String query,
        Model model,
        RedirectAttributes redirectAttributes
    ) {
        if (bindingResult.hasErrors()) {
            populateFlightsModel(model, query);
            model.addAttribute("error", "Please correct the highlighted flight details.");
            return "flights";
        }
        try {
            Instant departAt = form.getDepartAt().atZone(ZoneId.systemDefault()).toInstant();
            tripService.createTrip(
                form.getName(),
                form.getOrigin(),
                form.getDestination(),
                departAt,
                form.getCapacity(),
                form.getFare()
            );
            redirectAttributes.addFlashAttribute("success", "Flight " + form.getName().trim() + " created successfully.");
            return "redirect:/admin/flights";
        } catch (IllegalArgumentException ex) {
            populateFlightsModel(model, query);
            model.addAttribute("error", ex.getMessage());
            return "flights";
        }
    }

    @GetMapping("/{id}/edit")
    public String editForm(@PathVariable long id, Model model, RedirectAttributes redirectAttributes) {
        try {
            Trip trip = tripService.getTrip(id);
            TripForm form = new TripForm();
            form.setName(trip.name());
            form.setOrigin(trip.origin());
            form.setDestination(trip.destination());
            form.setDepartAt(trip.departAt().atZone(ZoneId.systemDefault()).toLocalDateTime());
            form.setCapacity(trip.capacity());
            form.setFare(trip.fare());
            model.addAttribute("trip", trip);
            model.addAttribute("tripForm", form);
            model.addAttribute("statusForm", toStatusForm(trip));
            model.addAttribute("tripStatuses", TripStatus.values());
            return "flight-edit";
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
            return "redirect:/admin/flights";
        }
    }

    @PostMapping("/{id}/edit")
    public String update(
        @PathVariable long id,
        @Valid @ModelAttribute("tripForm") TripForm form,
        BindingResult bindingResult,
        Model model,
        RedirectAttributes redirectAttributes
    ) {
        Trip trip;
        try {
            trip = tripService.getTrip(id);
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
            return "redirect:/admin/flights";
        }

        if (bindingResult.hasErrors()) {
            model.addAttribute("trip", trip);
            model.addAttribute("statusForm", toStatusForm(trip));
            model.addAttribute("tripStatuses", TripStatus.values());
            model.addAttribute("error", "Please correct the highlighted flight details.");
            return "flight-edit";
        }

        try {
            Instant departAt = form.getDepartAt().atZone(ZoneId.systemDefault()).toInstant();
            tripService.updateTrip(
                id,
                form.getName(),
                form.getOrigin(),
                form.getDestination(),
                departAt,
                form.getCapacity(),
                form.getFare()
            );
            redirectAttributes.addFlashAttribute("success", "Flight " + form.getName().trim() + " updated.");
            return "redirect:/admin/flights";
        } catch (IllegalArgumentException ex) {
            model.addAttribute("trip", trip);
            model.addAttribute("statusForm", toStatusForm(trip));
            model.addAttribute("tripStatuses", TripStatus.values());
            model.addAttribute("error", ex.getMessage());
            return "flight-edit";
        }
    }

    @PostMapping("/{id}/status")
    public String updateStatus(
        @PathVariable long id,
        @Valid @ModelAttribute("statusForm") TripStatusForm statusForm,
        BindingResult bindingResult,
        Model model,
        RedirectAttributes redirectAttributes
    ) {
        Trip trip;
        try {
            trip = tripService.getTrip(id);
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
            return "redirect:/admin/flights";
        }

        if (bindingResult.hasErrors()) {
            model.addAttribute("trip", trip);
            model.addAttribute("tripForm", toTripForm(trip));
            model.addAttribute("tripStatuses", TripStatus.values());
            model.addAttribute("error", "Please correct the flight status fields.");
            return "flight-edit";
        }

        try {
            Instant revised = statusForm.getRevisedDepartAt() != null
                ? statusForm.getRevisedDepartAt().atZone(ZoneId.systemDefault()).toInstant()
                : null;
            int notified = tripService.updateStatus(id, statusForm.getStatus(), revised, statusForm.getStatusNote());
            redirectAttributes.addFlashAttribute(
                "success",
                "Flight status updated to " + statusForm.getStatus().getDisplayName()
                    + ". " + notified + " passenger(s) notified."
            );
            return "redirect:/admin/flights/" + id + "/edit";
        } catch (IllegalArgumentException ex) {
            model.addAttribute("trip", trip);
            model.addAttribute("tripForm", toTripForm(trip));
            model.addAttribute("tripStatuses", TripStatus.values());
            model.addAttribute("error", ex.getMessage());
            return "flight-edit";
        }
    }

    private TripForm toTripForm(Trip trip) {
        TripForm form = new TripForm();
        form.setName(trip.name());
        form.setOrigin(trip.origin());
        form.setDestination(trip.destination());
        form.setDepartAt(trip.departAt().atZone(ZoneId.systemDefault()).toLocalDateTime());
        form.setCapacity(trip.capacity());
        form.setFare(trip.fare());
        return form;
    }

    private TripStatusForm toStatusForm(Trip trip) {
        TripStatusForm sf = new TripStatusForm();
        sf.setStatus(trip.status());
        if (trip.revisedDepartAt() != null) {
            sf.setRevisedDepartAt(trip.revisedDepartAt().atZone(ZoneId.systemDefault()).toLocalDateTime());
        }
        sf.setStatusNote(trip.statusNote());
        return sf;
    }

    @GetMapping("/manifest")
    public String manifestPicker(
        @RequestParam(name = "tripId", required = false) Long tripId,
        RedirectAttributes redirectAttributes
    ) {
        if (tripId != null) {
            return "redirect:/admin/flights/" + tripId + "/manifest";
        }
        List<Trip> flights = tripService.listTrips(null);
        if (flights.isEmpty()) {
            redirectAttributes.addFlashAttribute("error", "No flights available to show a manifest.");
            return "redirect:/admin/flights";
        }
        return "redirect:/admin/flights/" + flights.getFirst().id() + "/manifest";
    }

    @GetMapping("/{id}/manifest")
    public String manifest(@PathVariable long id, Model model, RedirectAttributes redirectAttributes) {
        try {
            Trip selectedTrip = tripService.getTrip(id);
            List<Trip> allFlights = tripService.listTrips(null);
            List<BookingView> rows = bookingService.manifestForTrip(id);
            long checkedInCount = rows.stream()
                .filter(b -> b.status() == BookingStatus.CHECKED_IN)
                .count();
            long activeCount = rows.stream()
                .filter(b -> b.status() != BookingStatus.CANCELLED)
                .count();

            model.addAttribute("selectedTrip", selectedTrip);
            model.addAttribute("flights", allFlights);
            model.addAttribute("manifestRows", rows);
            model.addAttribute("checkedInCount", checkedInCount);
            model.addAttribute("activeCount", activeCount);
            model.addAttribute("waitlistRows", waitlistService.listForTrip(id));
            return "manifest";
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("error", ex.getMessage());
            return "redirect:/admin/flights";
        }
    }

    private void populateFlightsModel(Model model, String query) {
        List<Trip> flights = tripService.listTrips(query);
        Map<Long, Integer> occupiedMap = new HashMap<>();
        Map<Long, Boolean> departedMap = new HashMap<>();
        for (Trip trip : flights) {
            occupiedMap.put(trip.id(), tripService.occupiedCount(trip.id()));
            departedMap.put(trip.id(), tripService.isDeparted(trip));
        }
        model.addAttribute("flights", flights);
        model.addAttribute("occupiedMap", occupiedMap);
        model.addAttribute("departedMap", departedMap);
        model.addAttribute("q", query != null ? query : "");
    }
}
