package com.flight_booking.controller;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public class BookingForm {

    @NotNull(message = "Please select a flight.")
    private Long tripId;

    @NotBlank(message = "Passenger name is required.")
    @Size(max = 120, message = "Passenger name must be at most 120 characters.")
    private String passenger;

    @NotBlank(message = "Mobile number is required.")
    @Pattern(regexp = "^[0-9+\\-()\\s]{6,25}$", message = "Enter a valid mobile number (6-25 digits/symbols).")
    private String phone;

    @Min(value = 0, message = "Seat must be 0 (Auto) or a positive seat number.")
    private Integer seat = 0;

    public Long getTripId() { return tripId; }
    public void setTripId(Long tripId) { this.tripId = tripId; }

    public String getPassenger() { return passenger; }
    public void setPassenger(String passenger) { this.passenger = passenger; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public Integer getSeat() { return seat; }
    public void setSeat(Integer seat) { this.seat = seat; }
}
