package com.flight_booking.model;

import java.math.BigDecimal;

public record DashboardStats(
    long totalFlights,
    long upcomingFlights,
    long totalBookings,
    long confirmedBookings,
    long checkedInBookings,
    long cancelledBookings,
    BigDecimal activeRevenue
) {}
