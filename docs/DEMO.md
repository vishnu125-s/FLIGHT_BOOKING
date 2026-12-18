# Demo Script & Viva Q&A

## 1. Flight Delay Alerts (10 Steps)
1. Sign in as Passenger (`passenger` / `passenger123`) at `/passenger/login`.
2. Open **Book a flight** (`/passenger/flights`) and book a seat on `SK-101 Morning Express`.
3. Note the PNR reference on the booking detail page and sign out.
4. Open `/admin/login` (`admin` / `admin123`) -> **Flights** -> click **Edit** on `SK-101 Morning Express`.
5. In **Flight Status & Delay Alerts**, choose **Delayed**, pick a revised departure +2 hours after original, add note `"Weather hold"`, and submit.
6. Verify the toast reports `"1 passenger(s) notified"`. Click **Update Status & Notify Passengers** again with the same time -> `"0 passenger(s) notified"` (idempotent `dedupe_key`).
7. On `/admin/flights`, verify `SK-101` shows the **Delayed** pill and struck-through original time.
8. Open `/track` in an incognito tab, enter the PNR + `9876543210`, and confirm the **Flight Delayed** banner appears.
9. Sign back in as Passenger -> observe the amber unread badge on the navbar bell, open `/passenger/notifications`, and verify struck-through original time + revised time.
10. Click **Mark read** and confirm the unread badge clears.

## 2. QR Boarding Pass & Gate Scanner (10 Steps)
1. As Passenger on `/passenger/home`, open your confirmed booking on `SK-101`.
2. Click **Check In Now** (inside the 48h–1h effective departure window).
3. Click **Printable Boarding Pass** (`/passenger/bookings/{id}/boarding-pass`).
4. Verify the ZXing-generated QR code renders alongside PNR, seat, and original/effective departure.
5. Click **Download QR (PNG)** to verify the ownership-protected `/passenger/bookings/{id}/qr.png` download.
6. Click **Print Boarding Pass** and confirm print preview hides navigation and prints only the pass.
7. Copy or scan the QR payload (`SKY1.<token>`) — verify it contains no personal data.
8. Sign in as Admin -> open **Gate Scanner** (`/admin/boarding/scan`), select `SK-101`, and verify via camera (`jsQR`) or manual token input.
9. Confirm the green **ACCEPTED - BOARDING APPROVED** panel appears with passenger name and seat, and the scan appears in **Last 10 Scans**.
10. Re-scan the same token -> confirm red **REJECTED - ALREADY_BOARDED** with the first boarding timestamp.

## 3. Smart Waiting List (10 Steps)
1. As Admin, open `/admin/bookings` and book all 6 seats on `SK-006 Demo Mini` (or book 5 as admin and 1 as `passenger`).
2. Register a second passenger (`pax2`) at `/passenger/register` and sign in at `/passenger/login`.
3. On `/passenger/flights`, verify `SK-006 Demo Mini` shows `0 / 6` open seats and a **Join waiting list** button.
4. Click **Join waiting list** -> redirected to `/passenger/waitlist` showing **Waiting** at position `#1`.
5. Attempt to join again -> blocked by service + `UNIQUE(trip_id, user_id, active)`.
6. As Admin on `/admin/flights/{id}/manifest`, scroll to **Waiting List** and verify `pax2` is listed at `#1`.
7. As Admin, cancel one of the existing bookings on `SK-006 Demo Mini`.
8. Immediately refresh `/admin/bookings` for `SK-006` -> header shows `0/6 (1 on hold for waiting list)`, blocking walk-ins.
9. As `pax2` on `/passenger/waitlist`, verify status is **Offered** with a live countdown timer and an alert in `/passenger/notifications`.
10. Click **Accept & Pick Seat**, select the freed seat, and confirm -> booking is created, waitlist entry becomes **Accepted**, and `WAITLIST_CONFIRMED` alert is issued.

## Likely Viva Questions & Answers
- **Q: How do you prevent double-booking or overbooking between a walk-in and a waitlist offer?**
  - *A:* Every booking, cancellation, and waitlist promotion acquires `SELECT id FROM booking_lock WHERE id = 1 FOR UPDATE`, `availableSeats` subtracts both `occupancy` rows and `OFFERED` holds, and `occupancy` enforces `PRIMARY KEY (trip_id, seat, segment)`.
- **Q: How is QR scan replay prevented under concurrent requests?**
  - *A:* `BoardingPassRepository.markBoardedIfIssued` executes an atomic `UPDATE boarding_passes SET status = 'BOARDED' ... WHERE token = ? AND status = 'ISSUED'`. Only the thread receiving `rows == 1` succeeds; the second sees `ALREADY_BOARDED`.
- **Q: Why does the QR code contain `SKY1.<token>` instead of passenger name or PNR?**
  - *A:* Keeping PII out of the QR payload prevents data leakage if a boarding pass is photographed or lost; all details are resolved server-side after verifying the 32-byte `SecureRandom` token.
- **Q: How does `effectiveDeparture()` keep delay handling consistent?**
  - *A:* `Trip.effectiveDeparture()` returns `COALESCE(revised_depart_at, depart_at)` and is used across booking cutoff, 48h/1h check-in window, departed filtering, and dashboard countdowns while preserving the original `depart_at` for display.
- **Q: How is passenger data isolation enforced?**
  - *A:* All passenger reads and mutations query by `id AND user_id` in the repository/service layer (`ResourceNotFoundException` -> HTTP 404), and Spring Security isolates `/admin/**` and `/passenger/**` into separate `SecurityFilterChain`s.
