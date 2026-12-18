package com.flight_booking.model;

public enum WaitlistStatus {
    WAITING("Waiting"),
    OFFERED("Offered"),
    ACCEPTED("Accepted"),
    DECLINED("Declined"),
    EXPIRED("Expired"),
    CANCELLED("Cancelled");

    private final String displayName;

    WaitlistStatus(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
