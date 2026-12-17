package com.flight_booking.config;

import com.flight_booking.model.UserRole;
import com.flight_booking.repository.UserRepository;
import java.time.Clock;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class UserSeedRunner implements ApplicationRunner {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;
    private final String adminUsername;
    private final String adminPassword;

    public UserSeedRunner(
        UserRepository userRepository,
        PasswordEncoder passwordEncoder,
        Clock clock,
        @Value("${app.admin.username:admin}") String adminUsername,
        @Value("${app.admin.password:admin123}") String adminPassword
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
        this.adminUsername = adminUsername;
        this.adminPassword = adminPassword;
    }

    @Override
    public void run(ApplicationArguments args) {
        Instant now = Instant.now(clock);
        if (!userRepository.existsByUsername(adminUsername)) {
            userRepository.create(
                adminUsername,
                passwordEncoder.encode(adminPassword),
                UserRole.ADMIN,
                "Skyline Admin",
                "9000000001",
                now
            );
        }
        if (!userRepository.existsByUsername("passenger")) {
            userRepository.create(
                "passenger",
                passwordEncoder.encode("passenger123"),
                UserRole.PASSENGER,
                "Demo Passenger",
                "9876543210",
                now
            );
        }
    }
}
