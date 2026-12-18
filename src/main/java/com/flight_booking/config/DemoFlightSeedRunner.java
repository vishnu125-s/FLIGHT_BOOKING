package com.flight_booking.config;

import com.flight_booking.model.Trip;
import com.flight_booking.repository.TripRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.seed.demo", havingValue = "true", matchIfMissing = true)
public class DemoFlightSeedRunner implements ApplicationRunner {

    private record SeedFlight(String name, String origin, String destination, int hoursFromNow, int capacity, BigDecimal fare) {}

    private static final List<SeedFlight> DEMO_FLIGHTS = List.of(
        new SeedFlight("SK-101 Morning Express", "New York (JFK)", "London (LHR)", 6, 36, new BigDecimal("540.00")),
        new SeedFlight("SK-204 Coastal Link", "San Francisco (SFO)", "Chicago (ORD)", 20, 30, new BigDecimal("320.00")),
        new SeedFlight("SK-318 Horizon", "Boston (BOS)", "Miami (MIA)", 36, 24, new BigDecimal("245.00")),
        new SeedFlight("SK-450 Transatlantic", "Washington (IAD)", "Paris (CDG)", 72, 42, new BigDecimal("610.00")),
        new SeedFlight("SK-006 Demo Mini", "Boston (BOS)", "New York (JFK)", 12, 6, new BigDecimal("140.00"))
    );

    private final TripRepository tripRepository;
    private final Clock clock;

    public DemoFlightSeedRunner(TripRepository tripRepository, Clock clock) {
        this.tripRepository = tripRepository;
        this.clock = clock;
    }

    @Override
    public void run(ApplicationArguments args) {
        Instant now = Instant.now(clock);
        List<Trip> upcoming = tripRepository.findUpcoming(null, now);
        Set<String> existingUpcomingNames = upcoming.stream()
            .map(Trip::name)
            .collect(Collectors.toSet());

        if (upcoming.size() < 4) {
            for (SeedFlight seed : DEMO_FLIGHTS) {
                if (!existingUpcomingNames.contains(seed.name())) {
                    tripRepository.create(
                        seed.name(),
                        seed.origin(),
                        seed.destination(),
                        now.plus(seed.hoursFromNow(), ChronoUnit.HOURS),
                        seed.capacity(),
                        seed.fare()
                    );
                }
            }
        } else {
            SeedFlight mini = DEMO_FLIGHTS.getLast();
            if (!existingUpcomingNames.contains(mini.name())) {
                tripRepository.create(
                    mini.name(),
                    mini.origin(),
                    mini.destination(),
                    now.plus(mini.hoursFromNow(), ChronoUnit.HOURS),
                    mini.capacity(),
                    mini.fare()
                );
            }
        }
    }
}
