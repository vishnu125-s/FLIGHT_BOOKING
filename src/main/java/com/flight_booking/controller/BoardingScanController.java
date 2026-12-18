package com.flight_booking.controller;

import com.flight_booking.model.ScanResult;
import com.flight_booking.service.BoardingPassService;
import com.flight_booking.service.TripService;
import java.security.Principal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
@RequestMapping("/admin/boarding")
public class BoardingScanController {

    private final BoardingPassService boardingPassService;
    private final TripService tripService;

    public BoardingScanController(BoardingPassService boardingPassService, TripService tripService) {
        this.boardingPassService = boardingPassService;
        this.tripService = tripService;
    }

    @GetMapping("/scan")
    public String scanPage(
        @RequestParam(name = "tripId", required = false) Long tripId,
        Model model
    ) {
        populateModel(model, tripId, null, "");
        return "admin-boarding-scan";
    }

    @PostMapping("/verify")
    public String verify(
        @RequestParam(name = "token", required = false) String token,
        @RequestParam(name = "tripId", required = false) Long tripId,
        Principal principal,
        Model model
    ) {
        String actor = principal != null ? principal.getName() : "admin";
        ScanResult result = boardingPassService.verifyAndBoard(token, tripId, actor);
        populateModel(model, tripId, result, token != null ? token : "");
        return "admin-boarding-scan";
    }

    private void populateModel(Model model, Long tripId, ScanResult result, String tokenInput) {
        model.addAttribute("activePage", "scanner");
        model.addAttribute("flights", tripService.listTrips(null));
        model.addAttribute("selectedTripId", tripId);
        model.addAttribute("scanResult", result);
        model.addAttribute("tokenInput", tokenInput);
        model.addAttribute("recentScans", boardingPassService.recentScans(10));
    }
}
