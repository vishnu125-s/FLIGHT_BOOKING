package com.flight_booking.model;

import java.time.Instant;

public record ScanResult(
    boolean accepted,
    String reason,
    String passenger,
    String flightName,
    String seatLabel,
    String reference,
    Instant boardedAt
) {}
