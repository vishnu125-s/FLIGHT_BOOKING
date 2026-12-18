# Flight Booking and Check-in System

Spring Boot 4.2.0 (Java 21+, Spring MVC, Thymeleaf, JdbcTemplate, H2 file DB, Spring Security, Bean Validation, ZXing + offline `jsQR`) with separate **Admin** (`/admin/**`) and **Passenger** (`/passenger/**`) portals plus a public PNR tracker (`/track`).

## Roles & Demo Credentials

| Role | Username | Password | Portal Login | Home URL |
| --- | --- | --- | --- | --- |
| `ADMIN` | `admin` | `admin123` | `/admin/login` | `/admin/dashboard` |
| `PASSENGER` | `passenger` | `passenger123` | `/passenger/login` | `/passenger/home` |

## Configuration Keys (`application.properties`)

- `app.checkin.opens-hours=48` — hours before effective departure when check-in opens
- `app.checkin.closes-hours=1` — hours before effective departure when check-in closes
- `app.waitlist.offer-minutes=15` — waiting-list seat offer hold duration before expiry
- `app.seed.demo=true` — idempotent startup top-up for demo flights (including `SK-006 Demo Mini`, 6 seats)

## Features & Routes

- **Public:** `/`, `/track`, `/passenger/login`, `/passenger/register`, `/admin/login`
- **Admin (`ROLE_ADMIN`):**
  - `/admin/dashboard`, `/admin/flights`, `/admin/flights/{id}/edit`, `/admin/flights/{id}/status`, `/admin/flights/{id}/manifest`
  - `/admin/bookings`, `/admin/bookings/{id}`, `/admin/bookings/{id}/checkin`, `/admin/bookings/{id}/cancel`, `/admin/bookings/{id}/boarding-pass`
  - `/admin/boarding/scan`, `/admin/boarding/verify` (QR gate scanner + last 10 scan audit log)
- **Passenger (`ROLE_PASSENGER`):**
  - `/passenger/home`, `/passenger/flights`, `/passenger/book/{tripId}`
  - `/passenger/bookings/{id}`, `/passenger/bookings/{id}/checkin`, `/passenger/bookings/{id}/cancel`, `/passenger/bookings/{id}/boarding-pass`, `/passenger/bookings/{id}/qr.png`
  - `/passenger/notifications`, `/passenger/notifications/{id}/read`, `/passenger/notifications/read-all`
  - `/passenger/waitlist`, `/passenger/waitlist/join/{tripId}`, `/passenger/waitlist/{id}/accept`, `/passenger/waitlist/{id}/decline`, `/passenger/waitlist/{id}/leave`

## Run & Test

```bash
./mvnw spring-boot:run
./mvnw test
```

Open **http://localhost:8088/**. See [docs/DEMO.md](docs/DEMO.md) for the step-by-step demo script and viva Q&A.
