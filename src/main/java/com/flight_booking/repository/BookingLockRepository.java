package com.flight_booking.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class BookingLockRepository {

    private final JdbcTemplate jdbcTemplate;

    public BookingLockRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void acquireLock() {
        jdbcTemplate.queryForObject("SELECT id FROM booking_lock WHERE id = 1 FOR UPDATE", Integer.class);
    }
}
