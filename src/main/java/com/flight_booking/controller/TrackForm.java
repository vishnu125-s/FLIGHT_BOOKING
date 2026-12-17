package com.flight_booking.controller;

import jakarta.validation.constraints.NotBlank;

public class TrackForm {

    @NotBlank(message = "PNR reference is required.")
    private String reference;

    @NotBlank(message = "Mobile number is required.")
    private String phone;

    public String getReference() { return reference; }
    public void setReference(String reference) { this.reference = reference; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
}
