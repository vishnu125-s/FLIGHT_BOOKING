package com.flight_booking.service;

import com.flight_booking.model.Booking;
import com.flight_booking.model.Notification;
import com.flight_booking.model.NotificationType;
import com.flight_booking.model.Trip;
import com.flight_booking.model.TripStatus;
import com.flight_booking.repository.BookingRepository;
import com.flight_booking.repository.NotificationRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final BookingRepository bookingRepository;
    private final Clock clock;

    public NotificationService(
        NotificationRepository notificationRepository,
        BookingRepository bookingRepository,
        Clock clock
    ) {
        this.notificationRepository = notificationRepository;
        this.bookingRepository = bookingRepository;
        this.clock = clock;
    }

    @Transactional
    public int notifyFlightStatusChange(Trip updatedTrip, Instant oldEffectiveDepart, Instant now) {
        List<Booking> affected = bookingRepository.findActiveUserBookingsForTrip(updatedTrip.id());
        if (affected.isEmpty()) {
            return 0;
        }
        NotificationType type = switch (updatedTrip.status()) {
            case DELAYED -> NotificationType.FLIGHT_DELAYED;
            case CANCELLED -> NotificationType.FLIGHT_CANCELLED;
            case ON_TIME -> NotificationType.FLIGHT_ON_TIME;
        };
        Instant newEffective = updatedTrip.effectiveDeparture();
        long newEpoch = updatedTrip.status() == TripStatus.CANCELLED
            ? 0L
            : (newEffective != null ? newEffective.getEpochSecond() : 0L);

        String title = switch (updatedTrip.status()) {
            case DELAYED -> updatedTrip.name() + " Delayed";
            case CANCELLED -> updatedTrip.name() + " Cancelled";
            case ON_TIME -> updatedTrip.name() + " Back On Time";
        };
        String noteSuffix = (updatedTrip.statusNote() != null && !updatedTrip.statusNote().isBlank())
            ? " Note: " + updatedTrip.statusNote()
            : "";

        int created = 0;
        for (Booking b : affected) {
            String message = switch (updatedTrip.status()) {
                case DELAYED -> "Flight " + updatedTrip.name() + " (" + updatedTrip.origin() + " -> "
                    + updatedTrip.destination() + ") for PNR " + b.reference() + " has a revised departure." + noteSuffix;
                case CANCELLED -> "Flight " + updatedTrip.name() + " (" + updatedTrip.origin() + " -> "
                    + updatedTrip.destination() + ") for PNR " + b.reference() + " has been cancelled." + noteSuffix;
                case ON_TIME -> "Flight " + updatedTrip.name() + " (" + updatedTrip.origin() + " -> "
                    + updatedTrip.destination() + ") for PNR " + b.reference() + " is back on original schedule." + noteSuffix;
            };
            String dedupeKey = updatedTrip.id() + ":" + b.id() + ":" + type.name() + ":" + newEpoch;
            boolean inserted = notificationRepository.insertIdempotent(
                b.userId(),
                b.id(),
                updatedTrip.id(),
                type,
                title,
                message,
                oldEffectiveDepart,
                updatedTrip.status() == TripStatus.CANCELLED ? null : newEffective,
                dedupeKey,
                now
            );
            if (inserted) {
                created++;
            }
        }
        return created;
    }

    @Transactional
    public void notifyWaitlist(
        long userId,
        Long bookingId,
        long tripId,
        NotificationType type,
        String title,
        String message,
        String dedupeKey
    ) {
        notificationRepository.insertIdempotent(
            userId,
            bookingId,
            tripId,
            type,
            title,
            message,
            null,
            null,
            dedupeKey,
            Instant.now(clock)
        );
    }

    public List<Notification> listForUser(long userId) {
        return notificationRepository.findByUser(userId);
    }

    public int countUnread(long userId) {
        return notificationRepository.countUnread(userId);
    }

    @Transactional
    public void markRead(long id, long userId) {
        if (!notificationRepository.existsByIdAndUser(id, userId)) {
            throw new ResourceNotFoundException("Notification not found.");
        }
        notificationRepository.markRead(id, userId, Instant.now(clock));
    }

    @Transactional
    public void markAllRead(long userId) {
        notificationRepository.markAllRead(userId, Instant.now(clock));
    }
}
