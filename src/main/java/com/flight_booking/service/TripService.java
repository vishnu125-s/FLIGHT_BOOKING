package com.flight_booking.service;

import com.flight_booking.model.Trip;
import com.flight_booking.repository.BookingRepository;
import com.flight_booking.repository.TripRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TripService {

    private final TripRepository tripRepository;
    private final BookingRepository bookingRepository;
    private final Clock clock;

    public TripService(TripRepository tripRepository, BookingRepository bookingRepository, Clock clock) {
        this.tripRepository = tripRepository;
        this.bookingRepository = bookingRepository;
        this.clock = clock;
    }

    public List<Trip> listTrips(String query) {
        return tripRepository.findAll(query);
    }

    public List<Trip> listUpcomingTrips(String query) {
        return tripRepository.findUpcoming(query, Instant.now(clock));
    }

    public boolean isDeparted(Trip trip) {
        return trip.isDeparted(Instant.now(clock));
    }

    public Trip getTrip(long id) {
        return tripRepository.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("Flight not found."));
    }

    public int occupiedCount(long tripId) {
        return bookingRepository.countOccupiedSeats(tripId);
    }

    @Transactional
    public long createTrip(String name, String origin, String destination, Instant departAt, int capacity, BigDecimal fare) {
        Instant now = Instant.now(clock);
        BookingRules.validateTripDepartureInFuture(departAt, now);
        validateTripFields(name, origin, destination, capacity, fare);
        return tripRepository.create(name.trim(), origin.trim(), destination.trim(), departAt, capacity, fare);
    }

    @Transactional
    public void updateTrip(long id, String name, String origin, String destination, Instant departAt, int capacity, BigDecimal fare) {
        getTrip(id);
        Instant now = Instant.now(clock);
        BookingRules.validateTripDepartureInFuture(departAt, now);
        validateTripFields(name, origin, destination, capacity, fare);
        int maxOccupiedSeat = bookingRepository.maxOccupiedSeat(id);
        if (capacity < maxOccupiedSeat) {
            throw new IllegalArgumentException(
                "Capacity cannot be reduced below already occupied seat #" + maxOccupiedSeat + "."
            );
        }
        tripRepository.update(id, name.trim(), origin.trim(), destination.trim(), departAt, capacity, fare);
    }

    private static void validateTripFields(String name, String origin, String destination, int capacity, BigDecimal fare) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Flight name is required.");
        }
        if (origin == null || origin.isBlank()) {
            throw new IllegalArgumentException("Origin is required.");
        }
        if (destination == null || destination.isBlank()) {
            throw new IllegalArgumentException("Destination is required.");
        }
        if (origin.trim().equalsIgnoreCase(destination.trim())) {
            throw new IllegalArgumentException("Origin and destination must be different.");
        }
        if (capacity < 1 || capacity > 300) {
            throw new IllegalArgumentException("Capacity must be between 1 and 300.");
        }
        if (fare == null || fare.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Fare must be greater than zero.");
        }
    }
}
