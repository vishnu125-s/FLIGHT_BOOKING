package com.flight_booking.model;

public enum CheckInState {
    NOT_OPEN_YET("Not Open Yet"),
    OPEN("Open"),
    CLOSED("Closed");

    private final String displayName;

    CheckInState(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
