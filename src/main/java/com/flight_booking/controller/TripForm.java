package com.flight_booking.controller;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import org.springframework.format.annotation.DateTimeFormat;

public class TripForm {

    @NotBlank(message = "Flight name is required.")
    @Size(max = 100, message = "Flight name must be at most 100 characters.")
    private String name;

    @NotBlank(message = "Origin is required.")
    @Size(max = 100, message = "Origin must be at most 100 characters.")
    private String origin;

    @NotBlank(message = "Destination is required.")
    @Size(max = 100, message = "Destination must be at most 100 characters.")
    private String destination;

    @NotNull(message = "Departure date and time is required.")
    @DateTimeFormat(pattern = "yyyy-MM-dd'T'HH:mm")
    private LocalDateTime departAt;

    @NotNull(message = "Capacity is required.")
    @Min(value = 1, message = "Capacity must be at least 1.")
    @Max(value = 300, message = "Capacity must be at most 300.")
    private Integer capacity = 36;

    @NotNull(message = "Fare is required.")
    @DecimalMin(value = "1.00", message = "Fare must be at least 1.00.")
    private BigDecimal fare = new BigDecimal("250.00");

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getOrigin() { return origin; }
    public void setOrigin(String origin) { this.origin = origin; }

    public String getDestination() { return destination; }
    public void setDestination(String destination) { this.destination = destination; }

    public LocalDateTime getDepartAt() { return departAt; }
    public void setDepartAt(LocalDateTime departAt) { this.departAt = departAt; }

    public Integer getCapacity() { return capacity; }
    public void setCapacity(Integer capacity) { this.capacity = capacity; }

    public BigDecimal getFare() { return fare; }
    public void setFare(BigDecimal fare) { this.fare = fare; }
}
