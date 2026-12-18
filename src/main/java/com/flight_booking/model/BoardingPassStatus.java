package com.flight_booking.model;

public enum BoardingPassStatus {
    ISSUED("Issued"),
    BOARDED("Boarded"),
    VOID("Voided");

    private final String displayName;

    BoardingPassStatus(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
