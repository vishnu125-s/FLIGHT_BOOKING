package com.flight_booking.model;

import java.time.Instant;

public record WaitlistView(
    long id,
    long tripId,
    String tripName,
    String origin,
    String destination,
    Instant effectiveDepartAt,
    long userId,
    String passengerName,
    String phone,
    WaitlistStatus status,
    Integer position,
    Instant offerExpiresAt,
    Long bookingId,
    Instant createdAt
) {}
