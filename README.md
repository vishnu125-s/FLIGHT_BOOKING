# Flight Booking and Check-in System

Spring Boot 4.2.0 (Java 21+, Spring MVC, Thymeleaf, JdbcTemplate, H2 file DB, Spring Security, Bean Validation) with separate **Admin** (`/admin/**`) and **Passenger** (`/passenger/**`) portals plus a public PNR tracker (`/track`).

## Roles & Demo Credentials

| Role | Username | Password | Portal Login | Home URL |
| --- | --- | --- | --- | --- |
| `ADMIN` | `admin` | `admin123` | `/admin/login` | `/admin/dashboard` |
| `PASSENGER` | `passenger` | `passenger123` | `/passenger/login` | `/passenger/home` |

## Routes

- **Public:** `/`, `/track`, `/passenger/login`, `/passenger/register`, `/admin/login`
- **Admin (`ROLE_ADMIN`):** `/admin/dashboard`, `/admin/flights`, `/admin/flights/{id}/edit`, `/admin/flights/{id}/manifest`, `/admin/bookings`, `/admin/bookings/{id}`, `/admin/bookings/{id}/checkin`, `/admin/bookings/{id}/cancel`, `/admin/bookings/{id}/boarding-pass`
- **Passenger (`ROLE_PASSENGER`):** `/passenger/home`, `/passenger/flights`, `/passenger/book/{tripId}`, `/passenger/bookings/{id}`, `/passenger/bookings/{id}/checkin`, `/passenger/bookings/{id}/cancel`, `/passenger/bookings/{id}/boarding-pass`

## Run & Test

```bash
./mvnw spring-boot:run
./mvnw test
```

Open **http://localhost:8088/**.
