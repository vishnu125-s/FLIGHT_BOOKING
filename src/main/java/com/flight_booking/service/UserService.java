package com.flight_booking.service;

import com.flight_booking.model.AppUser;
import com.flight_booking.model.UserRole;
import com.flight_booking.repository.UserRepository;
import java.time.Clock;
import java.time.Instant;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder, Clock clock) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
    }

    public AppUser getByUsername(String username) {
        return userRepository.findByUsername(username)
            .orElseThrow(() -> new IllegalArgumentException("Account not found."));
    }

    @Transactional
    public AppUser registerPassenger(
        String fullName,
        String phone,
        String username,
        String password,
        String confirmPassword
    ) {
        if (fullName == null || fullName.isBlank()) {
            throw new IllegalArgumentException("Full name is required.");
        }
        if (phone == null || !phone.trim().matches("^\\d{10}$")) {
            throw new IllegalArgumentException("Mobile number must be 10 digits.");
        }
        if (username == null || username.isBlank()) {
            throw new IllegalArgumentException("Username is required.");
        }
        if (password == null || password.length() < 8) {
            throw new IllegalArgumentException("Password must be at least 8 characters.");
        }
        if (!password.equals(confirmPassword)) {
            throw new IllegalArgumentException("Passwords do not match.");
        }
        if (userRepository.existsByUsername(username)) {
            throw new IllegalArgumentException("Username '" + username.trim() + "' is already taken.");
        }
        long id = userRepository.create(
            username.trim(),
            passwordEncoder.encode(password),
            UserRole.PASSENGER,
            fullName.trim(),
            phone.trim(),
            Instant.now(clock)
        );
        return userRepository.findById(id)
            .orElseThrow(() -> new IllegalStateException("Created user missing."));
    }
}
