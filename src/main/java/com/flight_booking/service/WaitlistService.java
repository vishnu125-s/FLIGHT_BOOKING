package com.flight_booking.service;

import com.flight_booking.model.AppUser;
import com.flight_booking.model.Trip;
import com.flight_booking.model.TripStatus;
import com.flight_booking.model.WaitlistEntry;
import com.flight_booking.model.WaitlistStatus;
import com.flight_booking.model.WaitlistView;
import com.flight_booking.repository.BookingLockRepository;
import com.flight_booking.repository.TripRepository;
import com.flight_booking.repository.WaitlistRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WaitlistService {

    private final BookingLockRepository lockRepository;
    private final WaitlistRepository waitlistRepository;
    private final TripRepository tripRepository;
    private final WaitlistEngine waitlistEngine;
    private final Clock clock;

    public WaitlistService(
        BookingLockRepository lockRepository,
        WaitlistRepository waitlistRepository,
        TripRepository tripRepository,
        WaitlistEngine waitlistEngine,
        Clock clock
    ) {
        this.lockRepository = lockRepository;
        this.waitlistRepository = waitlistRepository;
        this.tripRepository = tripRepository;
        this.waitlistEngine = waitlistEngine;
        this.clock = clock;
    }

    @Scheduled(fixedDelay = 30000)
    @Transactional
    public void scheduledExpireOffers() {
        lockRepository.acquireLock();
        waitlistEngine.expireOverdueOffersInternal(Instant.now(clock));
    }

    @Transactional
    public int expireOverdueOffers() {
        lockRepository.acquireLock();
        return waitlistEngine.expireOverdueOffersInternal(Instant.now(clock));
    }

    public int availableSeats(Trip trip) {
        return waitlistEngine.availableSeats(trip);
    }

    public int heldByWaitlist(long tripId) {
        return waitlistRepository.countOfferedForTrip(tripId);
    }

    @Transactional
    public WaitlistEntry join(long tripId, AppUser user) {
        lockRepository.acquireLock();
        Instant now = Instant.now(clock);
        waitlistEngine.expireOverdueOffersInternal(now);

        Trip trip = tripRepository.findById(tripId)
            .orElseThrow(() -> new IllegalArgumentException("Flight not found."));
        if (trip.status() == TripStatus.CANCELLED) {
            throw new IllegalArgumentException("Cannot join waiting list for a cancelled flight.");
        }
        if (trip.isDeparted(now)) {
            throw new IllegalArgumentException("Cannot join waiting list after departure.");
        }
        if (waitlistEngine.availableSeats(trip) > 0) {
            throw new IllegalArgumentException("Seats are available on this flight — please book directly.");
        }

        long id = waitlistRepository.insertWaiting(tripId, user.id(), user.fullName(), user.phone(), now);
        return waitlistRepository.findByIdAndUserId(id, user.id())
            .orElseThrow(() -> new IllegalStateException("Inserted waitlist entry missing."));
    }

    @Transactional
    public void leave(long waitlistId, long userId) {
        lockRepository.acquireLock();
        Instant now = Instant.now(clock);
        waitlistEngine.expireOverdueOffersInternal(now);

        WaitlistEntry entry = waitlistRepository.findByIdAndUserId(waitlistId, userId)
            .orElseThrow(() -> new ResourceNotFoundException("Waiting list entry not found."));
        if (entry.status() != WaitlistStatus.WAITING && entry.status() != WaitlistStatus.OFFERED) {
            throw new IllegalArgumentException("This waiting list entry is no longer active.");
        }
        boolean wasOffered = entry.status() == WaitlistStatus.OFFERED;
        waitlistRepository.markResolved(waitlistId, WaitlistStatus.CANCELLED, null, now);
        if (wasOffered) {
            tripRepository.findById(entry.tripId()).ifPresent(t -> waitlistEngine.promoteNextInternal(t, now));
        }
    }

    @Transactional
    public void decline(long waitlistId, long userId) {
        lockRepository.acquireLock();
        Instant now = Instant.now(clock);
        waitlistEngine.expireOverdueOffersInternal(now);

        WaitlistEntry entry = waitlistRepository.findByIdAndUserId(waitlistId, userId)
            .orElseThrow(() -> new ResourceNotFoundException("Waiting list entry not found."));
        if (entry.status() != WaitlistStatus.OFFERED) {
            throw new IllegalArgumentException("Only active offers can be declined.");
        }
        waitlistRepository.markResolved(waitlistId, WaitlistStatus.DECLINED, null, now);
        tripRepository.findById(entry.tripId()).ifPresent(t -> waitlistEngine.promoteNextInternal(t, now));
    }

    @Transactional
    public WaitlistEntry getOfferForUser(long waitlistId, long userId) {
        lockRepository.acquireLock();
        waitlistEngine.expireOverdueOffersInternal(Instant.now(clock));
        WaitlistEntry entry = waitlistRepository.findByIdAndUserId(waitlistId, userId)
            .orElseThrow(() -> new ResourceNotFoundException("Waiting list offer not found."));
        if (entry.status() != WaitlistStatus.OFFERED) {
            throw new IllegalArgumentException("This waiting list offer is no longer active.");
        }
        return entry;
    }

    @Transactional
    public List<WaitlistView> listForUser(long userId) {
        lockRepository.acquireLock();
        waitlistEngine.expireOverdueOffersInternal(Instant.now(clock));
        return waitlistRepository.findByUserId(userId).stream()
            .map(this::toView)
            .toList();
    }

    public List<WaitlistView> listForTrip(long tripId) {
        return waitlistRepository.findByTripId(tripId).stream()
            .map(this::toView)
            .toList();
    }

    private WaitlistView toView(WaitlistEntry entry) {
        Trip trip = tripRepository.findById(entry.tripId()).orElse(null);
        Integer position = entry.status() == WaitlistStatus.WAITING
            ? waitlistRepository.computePosition(entry.tripId(), entry.id())
            : null;
        return new WaitlistView(
            entry.id(),
            entry.tripId(),
            trip != null ? trip.name() : "Flight #" + entry.tripId(),
            trip != null ? trip.origin() : "-",
            trip != null ? trip.destination() : "-",
            trip != null ? trip.effectiveDeparture() : null,
            entry.userId(),
            entry.passengerName(),
            entry.phone(),
            entry.status(),
            position,
            entry.offerExpiresAt(),
            entry.bookingId(),
            entry.createdAt()
        );
    }
}
