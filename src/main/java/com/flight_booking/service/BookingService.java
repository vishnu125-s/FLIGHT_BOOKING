package com.flight_booking.service;

import com.flight_booking.model.Booking;
import com.flight_booking.model.BookingStatus;
import com.flight_booking.model.BookingView;
import com.flight_booking.model.CheckInState;
import com.flight_booking.model.DashboardStats;
import com.flight_booking.model.NotificationType;
import com.flight_booking.model.SeatCell;
import com.flight_booking.model.Trip;
import com.flight_booking.model.TripStatus;
import com.flight_booking.model.WaitlistEntry;
import com.flight_booking.model.WaitlistStatus;
import com.flight_booking.repository.BoardingPassRepository;
import com.flight_booking.repository.BookingLockRepository;
import com.flight_booking.repository.BookingRepository;
import com.flight_booking.repository.TripRepository;
import com.flight_booking.repository.WaitlistRepository;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BookingService {

    private final BookingLockRepository lockRepository;
    private final BookingRepository bookingRepository;
    private final TripRepository tripRepository;
    private final BoardingPassRepository boardingPassRepository;
    private final BoardingPassService boardingPassService;
    private final WaitlistRepository waitlistRepository;
    private final WaitlistEngine waitlistEngine;
    private final NotificationService notificationService;
    private final Clock clock;
    private final SecureRandom secureRandom;
    private final int checkInOpensHours;
    private final int checkInClosesHours;

    public BookingService(
        BookingLockRepository lockRepository,
        BookingRepository bookingRepository,
        TripRepository tripRepository,
        BoardingPassRepository boardingPassRepository,
        BoardingPassService boardingPassService,
        WaitlistRepository waitlistRepository,
        WaitlistEngine waitlistEngine,
        NotificationService notificationService,
        Clock clock,
        SecureRandom secureRandom,
        @Value("${app.checkin.opens-hours:48}") int checkInOpensHours,
        @Value("${app.checkin.closes-hours:1}") int checkInClosesHours
    ) {
        this.lockRepository = lockRepository;
        this.bookingRepository = bookingRepository;
        this.tripRepository = tripRepository;
        this.boardingPassRepository = boardingPassRepository;
        this.boardingPassService = boardingPassService;
        this.waitlistRepository = waitlistRepository;
        this.waitlistEngine = waitlistEngine;
        this.notificationService = notificationService;
        this.clock = clock;
        this.secureRandom = secureRandom;
        this.checkInOpensHours = checkInOpensHours;
        this.checkInClosesHours = checkInClosesHours;
    }

    public DashboardStats getDashboardStats() {
        Instant now = Instant.now(clock);
        Map<BookingStatus, Long> counts = bookingRepository.countByStatus();
        long confirmed = counts.getOrDefault(BookingStatus.CONFIRMED, 0L);
        long checkedIn = counts.getOrDefault(BookingStatus.CHECKED_IN, 0L);
        long cancelled = counts.getOrDefault(BookingStatus.CANCELLED, 0L);
        long totalBookings = confirmed + checkedIn + cancelled;
        return new DashboardStats(
            tripRepository.countTotal(),
            tripRepository.countUpcoming(now),
            totalBookings,
            confirmed,
            checkedIn,
            cancelled,
            bookingRepository.sumActiveRevenue()
        );
    }

    public List<BookingView> listBookings(String query, String status) {
        return bookingRepository.findAll(query, status);
    }

    public List<BookingView> recentBookings(int limit) {
        return bookingRepository.findRecent(limit);
    }

    public BookingView getBookingView(long id) {
        return bookingRepository.findViewById(id)
            .orElseThrow(() -> new IllegalArgumentException("Booking not found."));
    }

    public List<BookingView> listBookingsForUser(long userId) {
        return bookingRepository.findByUser(userId);
    }

    public BookingView getBookingViewForUser(long bookingId, long userId) {
        return bookingRepository.findViewByIdAndUserId(bookingId, userId)
            .orElseThrow(() -> new ResourceNotFoundException("Booking not found."));
    }

    public BookingView trackBooking(String reference, String phone) {
        if (reference == null || reference.isBlank()) {
            throw new IllegalArgumentException("PNR reference is required.");
        }
        if (phone == null || phone.isBlank()) {
            throw new IllegalArgumentException("Mobile number is required.");
        }
        return bookingRepository.findViewByReferenceAndPhone(reference, phone)
            .orElseThrow(() -> new IllegalArgumentException("No booking found matching that PNR reference and mobile number."));
    }

    public List<BookingView> manifestForTrip(long tripId) {
        return bookingRepository.findByTripId(tripId);
    }

    public Set<Integer> occupiedSeatsForTrip(long tripId) {
        return new HashSet<>(bookingRepository.findOccupiedSeats(tripId));
    }

    public int availableSeats(Trip trip) {
        return waitlistEngine.availableSeats(trip);
    }

    public int heldByWaitlist(long tripId) {
        return waitlistRepository.countOfferedForTrip(tripId);
    }

    public List<List<SeatCell>> buildSeatRows(Trip trip) {
        Set<Integer> occupied = occupiedSeatsForTrip(trip.id());
        int rows = (trip.capacity() + 5) / 6;
        List<List<SeatCell>> grid = new ArrayList<>(rows);
        for (int r = 0; r < rows; r++) {
            List<SeatCell> row = new ArrayList<>(6);
            for (int c = 1; c <= 6; c++) {
                int seatNum = r * 6 + c;
                if (seatNum <= trip.capacity()) {
                    row.add(new SeatCell(
                        seatNum,
                        BookingRules.seatLabel(seatNum),
                        BookingRules.seatPosition(seatNum),
                        occupied.contains(seatNum)
                    ));
                } else {
                    row.add(null);
                }
            }
            grid.add(row);
        }
        return grid;
    }

    public CheckInState checkInStateFor(Instant departAt) {
        return BookingRules.checkInState(departAt, Instant.now(clock), checkInOpensHours, checkInClosesHours);
    }

    public int getCheckInOpensHours() {
        return checkInOpensHours;
    }

    public int getCheckInClosesHours() {
        return checkInClosesHours;
    }

    @Transactional
    public Booking createBooking(long tripId, String passenger, String phone, Integer requestedSeat) {
        return createBooking(tripId, passenger, phone, requestedSeat, null);
    }

    @Transactional
    public Booking createBooking(long tripId, String passenger, String phone, Integer requestedSeat, Long userId) {
        lockRepository.acquireLock();
        Instant now = Instant.now(clock);
        waitlistEngine.expireOverdueOffersInternal(now);

        Trip trip = tripRepository.findById(tripId)
            .orElseThrow(() -> new IllegalArgumentException("Selected flight was not found."));
        if (waitlistEngine.availableSeats(trip) <= 0) {
            throw new IllegalArgumentException("Flight full - join the waiting list");
        }
        return createBookingLocked(trip, passenger, phone, requestedSeat, userId, now);
    }

    @Transactional
    public Booking acceptWaitlistOffer(long waitlistId, long userId, String passenger, String phone, Integer requestedSeat) {
        lockRepository.acquireLock();
        Instant now = Instant.now(clock);
        waitlistEngine.expireOverdueOffersInternal(now);

        WaitlistEntry entry = waitlistRepository.findByIdAndUserId(waitlistId, userId)
            .orElseThrow(() -> new ResourceNotFoundException("Waiting list offer not found."));
        if (entry.status() != WaitlistStatus.OFFERED) {
            throw new IllegalArgumentException("This waiting list offer is no longer active.");
        }

        Trip trip = tripRepository.findById(entry.tripId())
            .orElseThrow(() -> new IllegalArgumentException("Selected flight was not found."));
        String finalPassenger = (passenger != null && !passenger.isBlank()) ? passenger : entry.passengerName();
        String finalPhone = (phone != null && !phone.isBlank()) ? phone : entry.phone();

        Booking created = createBookingLocked(trip, finalPassenger, finalPhone, requestedSeat, userId, now);
        waitlistRepository.markResolved(waitlistId, WaitlistStatus.ACCEPTED, created.id(), now);
        notificationService.notifyWaitlist(
            userId,
            created.id(),
            trip.id(),
            NotificationType.WAITLIST_CONFIRMED,
            "Waitlist Confirmed - " + trip.name(),
            "Your seat " + BookingRules.seatLabel(created.seat()) + " on " + trip.name()
                + " is confirmed (PNR " + created.reference() + ").",
            "WL_CONF:" + waitlistId
        );
        return created;
    }

    private Booking createBookingLocked(
        Trip trip,
        String passenger,
        String phone,
        Integer requestedSeat,
        Long userId,
        Instant now
    ) {
        if (passenger == null || passenger.isBlank()) {
            throw new IllegalArgumentException("Passenger name is required.");
        }
        if (phone == null || phone.isBlank()) {
            throw new IllegalArgumentException("Mobile number is required.");
        }
        if (trip.status() == TripStatus.CANCELLED) {
            throw new IllegalArgumentException("This flight has been cancelled and is not accepting bookings.");
        }
        BookingRules.validateBookingOpen(trip.effectiveDeparture(), now);

        Set<Integer> occupied = new HashSet<>(bookingRepository.findOccupiedSeats(trip.id()));
        int seat = resolveSeat(trip, occupied, requestedSeat);

        String reference = nextUniqueReference();
        try {
            long bookingId = bookingRepository.insertBooking(
                trip.id(),
                passenger.trim(),
                phone.trim(),
                seat,
                trip.fare(),
                reference,
                now,
                userId
            );
            bookingRepository.insertOccupancy(trip.id(), seat, bookingId);
            return bookingRepository.findById(bookingId)
                .orElseThrow(() -> new IllegalStateException("Inserted booking missing."));
        } catch (DataIntegrityViolationException ex) {
            throw new IllegalArgumentException(
                "Seat " + BookingRules.seatLabel(seat) + " is already occupied. Please pick another seat.",
                ex
            );
        }
    }

    @Transactional
    public void checkIn(long bookingId) {
        Booking booking = bookingRepository.findById(bookingId)
            .orElseThrow(() -> new IllegalArgumentException("Booking not found."));
        doCheckIn(booking);
    }

    @Transactional
    public void checkInForUser(long bookingId, long userId) {
        lockRepository.acquireLock();
        Booking booking = bookingRepository.findByIdAndUserId(bookingId, userId)
            .orElseThrow(() -> new ResourceNotFoundException("Booking not found."));
        doCheckIn(booking);
    }

    private void doCheckIn(Booking booking) {
        lockRepository.acquireLock();
        Trip trip = tripRepository.findById(booking.tripId())
            .orElseThrow(() -> new IllegalArgumentException("Flight not found."));
        if (trip.status() == TripStatus.CANCELLED) {
            throw new IllegalArgumentException("Check-in is closed because this flight has been cancelled.");
        }

        Instant now = Instant.now(clock);
        BookingRules.validateCheckIn(booking.status(), trip.effectiveDeparture(), now, checkInOpensHours, checkInClosesHours);
        bookingRepository.markCheckedIn(booking.id(), now);
        boardingPassService.issueIfCheckedIn(booking.id());
    }

    @Transactional
    public void cancelBooking(long bookingId) {
        Booking booking = bookingRepository.findById(bookingId)
            .orElseThrow(() -> new IllegalArgumentException("Booking not found."));
        doCancel(booking);
    }

    @Transactional
    public void cancelBookingForUser(long bookingId, long userId) {
        lockRepository.acquireLock();
        Booking booking = bookingRepository.findByIdAndUserId(bookingId, userId)
            .orElseThrow(() -> new ResourceNotFoundException("Booking not found."));
        doCancel(booking);
    }

    private void doCancel(Booking booking) {
        lockRepository.acquireLock();
        Trip trip = tripRepository.findById(booking.tripId())
            .orElseThrow(() -> new IllegalArgumentException("Flight not found."));

        Instant now = Instant.now(clock);
        BookingRules.validateCancellation(booking.status(), trip.effectiveDeparture(), now);
        bookingRepository.markCancelled(booking.id(), now);
        bookingRepository.deleteOccupancyByBookingId(booking.id());
        boardingPassRepository.voidByBookingId(booking.id());
        waitlistEngine.promoteNextInternal(trip, now);
    }

    private int resolveSeat(Trip trip, Set<Integer> occupied, Integer requestedSeat) {
        if (requestedSeat == null || requestedSeat == 0) {
            for (int candidate = 1; candidate <= trip.capacity(); candidate++) {
                if (!occupied.contains(candidate)) {
                    return candidate;
                }
            }
            throw new IllegalArgumentException("No seats available on this flight.");
        }
        if (requestedSeat < 1 || requestedSeat > trip.capacity()) {
            throw new IllegalArgumentException("Seat number must be between 1 and " + trip.capacity() + ".");
        }
        if (occupied.contains(requestedSeat)) {
            throw new IllegalArgumentException(
                "Seat " + BookingRules.seatLabel(requestedSeat) + " is already booked. Please choose another seat."
            );
        }
        return requestedSeat;
    }

    private String nextUniqueReference() {
        for (int attempt = 0; attempt < 25; attempt++) {
            String candidate = BookingRules.generateReference(secureRandom);
            if (!bookingRepository.existsByReference(candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("Could not generate a unique PNR reference.");
    }
}
