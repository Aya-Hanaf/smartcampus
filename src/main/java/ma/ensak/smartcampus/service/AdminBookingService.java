package ma.ensak.smartcampus.service;

import ma.ensak.smartcampus.dto.BookingDecisionRequest;
import ma.ensak.smartcampus.dto.BookingResponse;
import ma.ensak.smartcampus.exception.InvalidRequestException;
import ma.ensak.smartcampus.exception.ResourceNotFoundException;
import ma.ensak.smartcampus.model.Booking;
import ma.ensak.smartcampus.model.BookingStatus;
import ma.ensak.smartcampus.repository.BookingRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class AdminBookingService {
    private static final int PAGE_SIZE = 25;

    private final BookingRepository bookings;
    private final AdminBookingNotificationService notifications;
    private final ApplicationEventPublisher events;
    private final String frontendUrl;

    public AdminBookingService(BookingRepository bookings,
                               AdminBookingNotificationService notifications,
                               ApplicationEventPublisher events,
                               @Value("${app.frontend-url:http://localhost:5173}") String frontendUrl) {
        this.bookings = bookings;
        this.notifications = notifications;
        this.events = events;
        this.frontendUrl = frontendUrl;
    }

    @Transactional(readOnly = true)
    public PendingPage pending(int page) {
        if (page < 0 || page > 10_000) {
            throw new InvalidRequestException("Numéro de page invalide.");
        }
        var result = bookings.findByStatusAndStartTimeAfterOrderByStartTimeAscIdAsc(
                BookingStatus.PENDING, LocalDateTime.now(), PageRequest.of(page, PAGE_SIZE));
        return new PendingPage(result.getContent().stream()
                .map(booking -> new PendingBooking(BookingResponse.from(booking),
                        booking.getUser().getFullName()))
                .toList(), result.hasNext());
    }

    @Transactional
    public BookingResponse decide(Long id, BookingDecisionRequest request) {
        Booking booking = bookings.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Réservation introuvable."));
        if (booking.getStatus() != BookingStatus.PENDING
                || !booking.getStartTime().isAfter(LocalDateTime.now())
                || !booking.getStartTime().equals(request.expectedStart())
                || !booking.getEndTime().equals(request.expectedEnd())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "La demande a changé ou ne peut plus être traitée. Actualisez la liste.");
        }

        if (request.decision() == BookingDecisionRequest.Decision.REFUSE) {
            if (request.reason() == null || request.reason().isBlank()) {
                throw new InvalidRequestException(AdminBookingNotificationService.REASON_REQUIRED);
            }
            booking.setStatus(BookingStatus.REFUSED);
            notifications.notifyRefusedByAdmin(id, request.reason());
        } else {
            booking.setStatus(BookingStatus.CONFIRMED);
            events.publishEvent(new BookingConfirmedEvent(id,
                    booking.getUser().getEmail(), booking.getUser().getFullName(),
                    booking.getRoom().getName(), booking.getRoom().getBuilding().getName(),
                    booking.getStartTime().toLocalDate(), booking.getStartTime().toLocalTime(),
                    booking.getEndTime().toLocalTime(), frontendUrl + "/my-bookings?cancel=" + id));
        }
        return BookingResponse.from(booking);
    }

    public record PendingPage(List<PendingBooking> bookings, boolean hasNext) {}
    public record PendingBooking(BookingResponse booking, String requesterName) {}
}
