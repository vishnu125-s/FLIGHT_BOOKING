package com.flight_booking.model;

public enum NotificationType {
    FLIGHT_DELAYED("Flight Delayed"),
    FLIGHT_CANCELLED("Flight Cancelled"),
    FLIGHT_ON_TIME("Flight On Time"),
    WAITLIST_OFFER("Waitlist Offer"),
    WAITLIST_EXPIRED("Waitlist Expired"),
    WAITLIST_CONFIRMED("Waitlist Confirmed");

    private final String displayName;

    NotificationType(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
