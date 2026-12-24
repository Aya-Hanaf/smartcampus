package ma.ensak.smartcampus.service;

import ma.ensak.smartcampus.dto.BookingRequest;
import ma.ensak.smartcampus.dto.BookingResponse;
import ma.ensak.smartcampus.exception.BookingConflictException;
import ma.ensak.smartcampus.exception.BookingForbiddenException;
import ma.ensak.smartcampus.exception.InvalidBookingException;
import ma.ensak.smartcampus.exception.ResourceNotFoundException;
import ma.ensak.smartcampus.exception.UserNotFoundException;
import ma.ensak.smartcampus.model.Booking;
import ma.ensak.smartcampus.model.BookingStatus;
import ma.ensak.smartcampus.model.Role;
import ma.ensak.smartcampus.model.Room;
import ma.ensak.smartcampus.model.RoomType;
import ma.ensak.smartcampus.model.User;
import ma.ensak.smartcampus.repository.BookingRepository;
import ma.ensak.smartcampus.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import static ma.ensak.smartcampus.repository.BookingRepository.ACTIVE_STATUSES;

/** Réservations : créer (SC-16), sans chevauchement (SC-37), lister (SC-38), annuler (SC-17), e-mail (SC-45). */
@Service
public class BookingService {

    static final LocalTime OPENING = LocalTime.of(8, 0);
    static final LocalTime CLOSING = LocalTime.of(19, 0);
    static final int STUDENT_MAX_UPCOMING = 3;
    static final Duration STUDENT_MAX_DURATION = Duration.ofHours(3);

    private final BookingRepository bookingRepository;
    private final UserRepository userRepository;
    private final ApplicationEventPublisher eventPublisher;   // SC-45
    private final String frontendUrl;                         // SC-45
    private final Clock clock;

    public BookingService(BookingRepository bookingRepository,
                          UserRepository userRepository,
                          ApplicationEventPublisher eventPublisher,
                          @Value("${app.frontend-url:http://localhost:5173}") String frontendUrl) {
        this.bookingRepository = bookingRepository;
        this.userRepository = userRepository;
        this.eventPublisher = eventPublisher;
        this.frontendUrl = frontendUrl;
        this.clock = Clock.systemDefaultZone();
    }

    @Transactional
    public BookingResponse create(String email, BookingRequest request) {
        User user = currentUser(email);
        LocalDateTime start = request.start();
        LocalDateTime end = request.end();

        checkSlot(start, end);

        // Verrou sur la salle : deux demandes simultanées sont traitées l'une après l'autre
        Room room = bookingRepository.findRoomForUpdate(request.roomId())
                .orElseThrow(() -> new ResourceNotFoundException("Salle introuvable."));

        BookingStatus status = checkRoleRules(user, room, start, end);

        if (bookingRepository.existsOverlap(room.getId(), start, end, ACTIVE_STATUSES)) {
            throw new BookingConflictException();
        }

        Booking saved = bookingRepository.save(new Booking(user, room, start, end, status));

        // SC-45 : l'e-mail partira après l'enregistrement (voir BookingConfirmationListener)
        if (saved.getStatus() == BookingStatus.CONFIRMED) {
            eventPublisher.publishEvent(new BookingConfirmedEvent(
                    saved.getId(),
                    user.getEmail(),
                    user.getFullName(),
                    room.getName(),
                    room.getBuilding().getName(),
                    start.toLocalDate(),
                    start.toLocalTime(),
                    end.toLocalTime(),
                    frontendUrl + "/my-bookings?cancel=" + saved.getId()));
        }

        return BookingResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<BookingResponse> myBookings(String email) {
        User user = currentUser(email);
        return bookingRepository.findAllOfUser(user.getId()).stream()
                .map(BookingResponse::from)
                .toList();
    }

    @Transactional
    public void cancel(String email, Long bookingId) {
        User user = currentUser(email);
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Réservation introuvable."));

        // Règle de sécurité : on ne touche qu'à ses propres réservations
        if (!booking.getUser().getId().equals(user.getId())) {
            throw new BookingForbiddenException("Vous ne pouvez annuler que vos propres réservations.");
        }
        if (booking.getStatus() == BookingStatus.CANCELLED) {
            throw new InvalidBookingException("Cette réservation est déjà annulée.");
        }
        if (!booking.getStartTime().isAfter(LocalDateTime.now(clock))) {
            throw new InvalidBookingException("Une réservation déjà commencée ne peut plus être annulée.");
        }
        booking.setStatus(BookingStatus.CANCELLED);
    }

    /** Règle 4 : créneau dans le futur, le même jour, entre 8 h et 19 h, du lundi au samedi. */
    private void checkSlot(LocalDateTime start, LocalDateTime end) {
        if (!end.isAfter(start)) {
            throw new InvalidBookingException("L'heure de fin doit être après l'heure de début.");
        }
        if (!start.isAfter(LocalDateTime.now(clock))) {
            throw new InvalidBookingException("Impossible de réserver un créneau passé.");
        }
        if (!start.toLocalDate().equals(end.toLocalDate())) {
            throw new InvalidBookingException("Une réservation doit commencer et finir le même jour.");
        }
        if (start.getDayOfWeek() == DayOfWeek.SUNDAY) {
            throw new InvalidBookingException("Les salles ne sont pas réservables le dimanche.");
        }
        if (start.toLocalTime().isBefore(OPENING) || end.toLocalTime().isAfter(CLOSING)) {
            throw new InvalidBookingException("Les réservations sont possibles entre 8 h et 19 h.");
        }
    }

    /** Règles 2 et 5 selon le rôle ; renvoie le statut de départ de la réservation. */
    private BookingStatus checkRoleRules(User user, Room room, LocalDateTime start, LocalDateTime end) {
        if (user.getRole() == Role.STUDENT) {
            if (room.getType() != RoomType.WORK) {
                throw new BookingForbiddenException("Les étudiants peuvent réserver uniquement les salles de travail.");
            }
            if (Duration.between(start, end).compareTo(STUDENT_MAX_DURATION) > 0) {
                throw new InvalidBookingException("Un étudiant peut réserver au plus 3 heures d'affilée.");
            }
            long upcoming = bookingRepository.countUpcoming(user.getId(), LocalDateTime.now(clock), ACTIVE_STATUSES);
            if (upcoming >= STUDENT_MAX_UPCOMING) {
                throw new InvalidBookingException("Vous avez déjà 3 réservations à venir : annulez-en une pour réserver.");
            }
            return BookingStatus.CONFIRMED;
        }
        // Enseignant : un amphithéâtre attend la validation de l'administration (SC-43)
        if (user.getRole() == Role.TEACHER && room.getType() == RoomType.AMPHITHEATER) {
            return BookingStatus.PENDING;
        }
        return BookingStatus.CONFIRMED;
    }

    private User currentUser(String email) {
        return userRepository.findByEmailIgnoreCase(email).orElseThrow(UserNotFoundException::new);
    }
}