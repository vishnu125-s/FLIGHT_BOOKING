package com.flight_booking.controller;

import com.flight_booking.model.TripStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;
import org.springframework.format.annotation.DateTimeFormat;

public class TripStatusForm {

    @NotNull(message = "Status is required.")
    private TripStatus status = TripStatus.ON_TIME;

    @DateTimeFormat(pattern = "yyyy-MM-dd'T'HH:mm")
    private LocalDateTime revisedDepartAt;

    @Size(max = 200, message = "Note must be at most 200 characters.")
    private String statusNote;

    public TripStatus getStatus() { return status; }
    public void setStatus(TripStatus status) { this.status = status; }

    public LocalDateTime getRevisedDepartAt() { return revisedDepartAt; }
    public void setRevisedDepartAt(LocalDateTime revisedDepartAt) { this.revisedDepartAt = revisedDepartAt; }

    public String getStatusNote() { return statusNote; }
    public void setStatusNote(String statusNote) { this.statusNote = statusNote; }
}
