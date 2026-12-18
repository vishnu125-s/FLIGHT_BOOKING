package com.flight_booking.model;

public enum TripStatus {
    ON_TIME("On Time"),
    DELAYED("Delayed"),
    CANCELLED("Cancelled");

    private final String displayName;

    TripStatus(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
