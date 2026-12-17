package com.flight_booking.model;

public record SeatCell(
    int number,
    String label,
    String position,
    boolean occupied
) {}
