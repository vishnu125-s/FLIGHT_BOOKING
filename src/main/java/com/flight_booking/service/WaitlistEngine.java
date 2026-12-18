package com.flight_booking.service;

import com.flight_booking.model.NotificationType;
import com.flight_booking.model.Trip;
import com.flight_booking.model.TripStatus;
import com.flight_booking.model.WaitlistEntry;
import com.flight_booking.model.WaitlistStatus;
import com.flight_booking.repository.BookingRepository;
import com.flight_booking.repository.TripRepository;
import com.flight_booking.repository.WaitlistRepository;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class WaitlistEngine {

    private final WaitlistRepository waitlistRepository;
    private final BookingRepository bookingRepository;
    private final TripRepository tripRepository;
    private final NotificationService notificationService;
    private final int offerMinutes;

    public WaitlistEngine(
        WaitlistRepository waitlistRepository,
        BookingRepository bookingRepository,
        TripRepository tripRepository,
        NotificationService notificationService,
        @Value("${app.waitlist.offer-minutes:15}") int offerMinutes
    ) {
        this.waitlistRepository = waitlistRepository;
        this.bookingRepository = bookingRepository;
        this.tripRepository = tripRepository;
        this.notificationService = notificationService;
        this.offerMinutes = offerMinutes;
    }

    public int availableSeats(Trip trip) {
        int occupied = bookingRepository.countOccupiedSeats(trip.id());
        int offered = waitlistRepository.countOfferedForTrip(trip.id());
        return Math.max(0, trip.capacity() - occupied - offered);
    }

    public int expireOverdueOffersInternal(Instant now) {
        List<WaitlistEntry> expired = waitlistRepository.findExpiredOffers(now);
        if (expired.isEmpty()) {
            return 0;
        }
        Set<Long> affectedTrips = new LinkedHashSet<>();
        for (WaitlistEntry entry : expired) {
            waitlistRepository.markResolved(entry.id(), WaitlistStatus.EXPIRED, null, now);
            affectedTrips.add(entry.tripId());
            tripRepository.findById(entry.tripId()).ifPresent(trip ->
                notificationService.notifyWaitlist(
                    entry.userId(),
                    null,
                    trip.id(),
                    NotificationType.WAITLIST_EXPIRED,
                    "Waitlist Offer Expired - " + trip.name(),
                    "Your seat offer for " + trip.name() + " expired before acceptance.",
                    "WL_EXP:" + entry.id()
                )
            );
        }
        for (Long tripId : affectedTrips) {
            tripRepository.findById(tripId).ifPresent(trip -> promoteNextInternal(trip, now));
        }
        return expired.size();
    }

    public void promoteNextInternal(Trip trip, Instant now) {
        if (trip.status() == TripStatus.CANCELLED || trip.isDeparted(now)) {
            waitlistRepository.cancelAllActiveForTrip(trip.id(), now);
            return;
        }
        int free = availableSeats(trip);
        if (free <= 0) {
            return;
        }
        List<WaitlistEntry> waiting = waitlistRepository.findWaitingForTrip(trip.id());
        for (WaitlistEntry entry : waiting) {
            if (free <= 0) {
                break;
            }
            Instant expiresAt = now.plus(offerMinutes, ChronoUnit.MINUTES);
            waitlistRepository.markOffered(entry.id(), expiresAt);
            notificationService.notifyWaitlist(
                entry.userId(),
                null,
                trip.id(),
                NotificationType.WAITLIST_OFFER,
                "Seat Available - " + trip.name(),
                "A seat opened on " + trip.name() + " (" + trip.origin() + " -> " + trip.destination()
                    + "). Accept your offer within " + offerMinutes + " minutes.",
                "WL_OFFER:" + entry.id()
            );
            free--;
        }
    }
}
