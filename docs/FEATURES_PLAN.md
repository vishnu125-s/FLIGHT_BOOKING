# Features Implementation Plan (Phase 0 Recon)

## 1. Current Codebase Inventory
- **Controllers:** `AuthController` (`/`, `/admin/login`, `/passenger/login`, `/access-denied`), `DashboardController` (`/admin/dashboard`), `FlightController` (`/admin/flights`, `/{id}/edit`, `/manifest`, `/{id}/manifest`), `BookingController` (`/admin/bookings`, `/{id}`, `/checkin`, `/cancel`, `/boarding-pass`), `PassengerController` (`/passenger/register`, `/home`, `/flights`, `/book/{tripId}`, `/bookings/{id}`, `/checkin`, `/cancel`, `/boarding-pass`), `TrackController` (`/track`), `GlobalModelAttributes`.
- **Services:** `BookingRules` (pure static rules), `BookingService` (stats, book, checkIn, cancel, track, seatRows), `TripService` (CRUD, listUpcomingTrips, isDeparted), `UserService` (`registerPassenger`, `getByUsername`).
- **Repositories (JdbcTemplate):** `TripRepository`, `BookingRepository`, `UserRepository`, `BookingLockRepository`.
- **Schema (`schema.sql`):** `users`, `trips(id, name, origin, destination, depart_at, capacity, fare)`, `bookings(id, trip_id, passenger, phone, seat, status, amount, reference, checked_in_at, created_at, cancelled_at, user_id)`, `occupancy(trip_id, seat, segment, booking_id)`, `booking_lock(id)`.
- **Templates & Tests:** `layout.html`, `landing.html`, `admin-login.html`, `passenger-login.html`, `passenger-register.html`, `dashboard.html`, `flights.html`, `flight-edit.html`, `bookings.html`, `booking-detail.html`, `boarding-pass.html`, `manifest.html`, `track.html`, `passenger-*.html`; Tests: `BookingRulesTest`, `BookingServiceIntegrationTest`, `WebSecurityAndMvcTest`, `FlightBookingApplicationTests`.

## 2. Planned Changes & Integration Points
- **Phase 1 (Delay Alerts):**
  - `schema.sql`: Add `trips.status`, `revised_depart_at`, `status_note`, `status_updated_at`; add `notifications` table with `dedupe_key UNIQUE`.
  - Models/Repos/Services: `TripStatus`, update `Trip` (`effectiveDeparture()`, `isDelayed()`, `isCancelled()`), `Notification`, `NotificationRepository`, `NotificationService` (idempotent insert catching duplicate key).
  - Integration: `BookingRules` / `BookingService` / `TripService` / `TripRepository` / `DashboardController` use `effectiveDeparture()`; `FlightController` adds status form on `flight-edit.html`; `PassengerController` adds `/passenger/notifications` + bell count in `GlobalModelAttributes`; banners on `passenger-home.html`, `passenger-booking-detail.html`, `track.html`, `flights.html`.
- **Phase 2 (QR Boarding Pass):**
  - `pom.xml`: Add `com.google.zxing:core` + `javase`. Download `jsQR.js` (MIT) into `src/main/resources/static/js/vendor/jsQR.js`.
  - `schema.sql`: Add `boarding_passes` and `boarding_scans`.
  - Models/Repos/Services: `BoardingPass`, `BoardingScan`, `BoardingPassRepository`, `BoardingPassService` (issue inside `BookingService.doCheckIn`, lazy issue for legacy `CHECKED_IN`, ZXing SVG/PNG `"SKY1." + token`, atomic `UPDATE ... WHERE token=? AND status='ISSUED'`, void on flight cancel).
  - Controllers/UI: `PassengerController` PNG download `/passenger/bookings/{id}/qr.png`; `BoardingScanController` (`/admin/boarding/scan`, `/admin/boarding/verify`); extend `boarding-pass.html`, add `admin-boarding-scan.html`.
- **Phase 3 (Smart Waiting List):**
  - `schema.sql`: Add `waitlist` table with `UNIQUE(trip_id, user_id, active)`.
  - Models/Repos/Services: `WaitlistEntry`, `WaitlistStatus`, `WaitlistRepository`, `WaitlistService` (`availableSeats`, `join`, `leave`, `promoteNext`, `decline`, `expireOverdue` via `@Scheduled(fixedDelay = 30000)` + lazy calls).
  - Integration: Hook `availableSeats` into `BookingService.createBooking` / `buildSeatRows` / `PassengerController` / `BookingController`; hook `promoteNext` into `BookingService.doCancel`; `DemoFlightSeedRunner` adds `SK-006 Demo Mini` (6 seats); add `passenger-waitlist.html`, update `manifest.html` and `passenger-flights.html`.

## 3. Risks & Mitigations
- **Concurrency (Seat vs Offer vs Scan):** All seat/offer/cancel writes acquire `booking_lock` (`FOR UPDATE`); QR boarding uses atomic conditional `UPDATE` checking `rows == 1`.
- **Existing H2 Data:** Use `CREATE TABLE IF NOT EXISTS` and `ALTER TABLE ... ADD COLUMN IF NOT EXISTS` so existing `./data/flightdb` upgrades cleanly.
- **Offline Build/Tests:** Verify ZXing JAR resolution and `jsQR.js` vendor bundling in Phase 2.
