package ma.ensak.smartcampus.service;

import ma.ensak.smartcampus.dto.BookingRequest;
import ma.ensak.smartcampus.dto.BookingResponse;
import ma.ensak.smartcampus.dto.RecurringBookingRequest;
import ma.ensak.smartcampus.dto.RecurringBookingResponse;
import ma.ensak.smartcampus.dto.RecurringOccurrence;
import ma.ensak.smartcampus.dto.RescheduleRequest;
import ma.ensak.smartcampus.exception.BookingConflictException;
import ma.ensak.smartcampus.exception.BookingForbiddenException;
import ma.ensak.smartcampus.exception.InvalidBookingException;
import ma.ensak.smartcampus.exception.ResourceNotFoundException;
import ma.ensak.smartcampus.exception.UserNotFoundException;
import ma.ensak.smartcampus.model.Booking;
import ma.ensak.smartcampus.model.BookingStatus;
import ma.ensak.smartcampus.model.NotificationType;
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
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static ma.ensak.smartcampus.repository.BookingRepository.ACTIVE_STATUSES;

/**
 * Réservations : créer (SC-16), sans chevauchement (SC-37), lister (SC-38), annuler (SC-17), e-mail (SC-45),
 * déplacer (SC-39), série hebdomadaire (SC-40), confirmer sa présence (SC-62).
 */
@Service
public class BookingService {

    static final LocalTime OPENING = LocalTime.of(8, 0);
    static final LocalTime CLOSING = LocalTime.of(19, 0);
    static final int STUDENT_MAX_UPCOMING = 3;
    static final Duration STUDENT_MAX_DURATION = Duration.ofHours(3);
    /** SC-62 : la présence se confirme de 10 min avant à 15 min après le début. */
    static final Duration CHECK_IN_OPENS_BEFORE = Duration.ofMinutes(10);
    static final Duration CHECK_IN_CLOSES_AFTER = Duration.ofMinutes(15);
    /** SC-40 : nombre maximal de séances dans une série. */
    static final int MAX_SERIES_WEEKS = 20;

    private final BookingRepository bookingRepository;
    private final UserRepository userRepository;
    private final ApplicationEventPublisher eventPublisher;   // SC-45
    private final String frontendUrl;                         // SC-45
    private final NotificationService notificationService;    // SC-40
    private final LocalDate semesterEnd;                      // SC-40
    private final Clock clock;
    private final ClosureLock closureLock;
    private final ClosureAvailability closureAvailability;

    public BookingService(BookingRepository bookingRepository,
                          UserRepository userRepository,
                          ApplicationEventPublisher eventPublisher,
                          @Value("${app.frontend-url:http://localhost:5173}") String frontendUrl,
                          NotificationService notificationService,
                          @Value("${app.semester-end:2027-06-30}") LocalDate semesterEnd,
                          ClosureLock closureLock, ClosureAvailability closureAvailability) {
        this.bookingRepository = bookingRepository;
        this.userRepository = userRepository;
        this.eventPublisher = eventPublisher;
        this.frontendUrl = frontendUrl;
        this.notificationService = notificationService;
        this.semesterEnd = semesterEnd;
        this.clock = Clock.systemDefaultZone();
        this.closureLock = closureLock;
        this.closureAvailability = closureAvailability;
    }

    @Transactional
    public BookingResponse create(String email, BookingRequest request) {
        User user = currentUser(email);
        LocalDateTime start = request.start();
        LocalDateTime end = request.end();

        checkSlot(start, end);

        // Verrou sur la salle : deux demandes simultanées sont traitées l'une après l'autre
        closureLock.forBooking();
        Room room = lockActiveRoom(request.roomId());
        closureAvailability.requireOpen(room.getId(), start, end);

        BookingStatus status = checkRoleRules(user, room, start, end, true);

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
        Booking booking = lockOwnBooking(user, bookingId,
                "Vous ne pouvez annuler que vos propres réservations.");
        if (booking.getStatus() == BookingStatus.CANCELLED) {
            throw new InvalidBookingException("Cette réservation est déjà annulée.");
        }
        if (booking.getStatus() == BookingStatus.RELEASED) {
            throw new InvalidBookingException("Cette réservation a déjà été libérée.");
        }
        if (booking.getStatus() == BookingStatus.REFUSED) {
            throw new InvalidBookingException("Cette réservation a déjà été refusée.");
        }
        if (!booking.getStartTime().isAfter(LocalDateTime.now(clock))) {
            throw new InvalidBookingException("Une réservation déjà commencée ne peut plus être annulée.");
        }
        booking.setStatus(BookingStatus.CANCELLED);
    }

    // ---------------------------------------------------------------- SC-39 : déplacer une réservation

    /**
     * Le nouveau créneau est vérifié comme une nouvelle réservation. S'il est pris, une exception est levée
     * avant toute modification : l'ancienne réservation reste telle quelle.
     */
    @Transactional
    public BookingResponse reschedule(String email, Long bookingId, RescheduleRequest request) {
        User user = currentUser(email);
        closureLock.forBooking();
        // Même ordre que la désactivation : salle, puis réservation.
        Long roomId = bookingRepository.findRoomIdByBookingId(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Réservation introuvable."));
        Room room = lockRoom(roomId);
        Booking booking = lockOwnBooking(user, bookingId,
                "Vous ne pouvez modifier que vos propres réservations.");
        requireActive(room);
        if (booking.getStatus() != BookingStatus.CONFIRMED && booking.getStatus() != BookingStatus.PENDING) {
            throw new InvalidBookingException("Seule une réservation en cours de validité peut être modifiée.");
        }
        if (!booking.getStartTime().isAfter(LocalDateTime.now(clock))) {
            throw new InvalidBookingException("Une réservation déjà commencée ne peut plus être modifiée.");
        }

        LocalDateTime start = request.start();
        LocalDateTime end = request.end();
        checkSlot(start, end);
        closureAvailability.requireOpen(room.getId(), start, end);
        BookingStatus status = checkRoleRules(user, room, start, end, false);

        if (bookingRepository.existsOverlapExcluding(room.getId(), start, end, ACTIVE_STATUSES, booking.getId())) {
            throw new BookingConflictException();
        }
        booking.reschedule(start, end, status);
        return BookingResponse.from(booking);
    }

    // ---------------------------------------------------------------- SC-40 : réservation hebdomadaire

    /** Liste chaque semaine de la série, libre ou en conflit, sans rien enregistrer. */
    @Transactional
    public List<RecurringOccurrence> previewSeries(String email, RecurringBookingRequest request) {
        User user = currentUser(email);
        closureLock.forBooking();
        Room room = lockActiveRoom(request.roomId());
        checkSeriesRules(user, room, request);
        return occurrences(room, request);
    }

    /** Crée les semaines libres et ignore celles en conflit (elles sont renvoyées dans "skipped"). */
    @Transactional
    public RecurringBookingResponse createSeries(String email, RecurringBookingRequest request) {
        User user = currentUser(email);
        closureLock.forBooking();
        Room room = lockActiveRoom(request.roomId());
        checkSeriesRules(user, room, request);

        BookingStatus status = checkRoleRules(user, room,
                request.firstDate().atTime(request.startTime()), request.firstDate().atTime(request.endTime()), false);
        String seriesId = UUID.randomUUID().toString();
        List<BookingResponse> created = new ArrayList<>();
        List<RecurringOccurrence> skipped = new ArrayList<>();

        for (RecurringOccurrence occurrence : occurrences(room, request)) {
            if (!occurrence.available()) {
                skipped.add(occurrence);
                continue;
            }
            Booking booking = new Booking(user, room,
                    occurrence.date().atTime(request.startTime()), occurrence.date().atTime(request.endTime()), status);
            booking.setSeriesId(seriesId);
            created.add(BookingResponse.from(bookingRepository.save(booking)));
        }
        if (created.isEmpty()) {
            throw new BookingConflictException();
        }
        notificationService.notify(user.getEmail(), NotificationType.BOOKING_SERIES_CREATED,
                "Série de réservations créée",
                "%s (%s) : %d séance(s) réservée(s), %d semaine(s) ignorée(s) car déjà prises.".formatted(
                        room.getName(), room.getBuilding().getName(), created.size(), skipped.size()),
                created.get(0).id());
        return new RecurringBookingResponse(seriesId, created, skipped);
    }

    /** Annule toutes les séances à venir d'une série (une séance seule s'annule avec cancel). */
    @Transactional
    public int cancelSeries(String email, String seriesId) {
        User user = currentUser(email);
        List<Long> series = bookingRepository.findSeriesBookingIds(seriesId, user.getId());
        if (series.isEmpty()) {
            throw new ResourceNotFoundException("Série introuvable.");
        }
        LocalDateTime now = LocalDateTime.now(clock);
        int cancelled = 0;
        for (Long id : series) {
            Booking booking = bookingRepository.findByIdForUpdate(id)
                    .orElseThrow(() -> new ResourceNotFoundException("Réservation introuvable."));
            boolean active = booking.getStatus() == BookingStatus.CONFIRMED || booking.getStatus() == BookingStatus.PENDING;
            if (active && booking.getStartTime().isAfter(now)) {
                booking.setStatus(BookingStatus.CANCELLED);
                cancelled++;
            }
        }
        return cancelled;
    }

    private void checkSeriesRules(User user, Room room, RecurringBookingRequest request) {
        if (user.getRole() == Role.STUDENT) {
            throw new BookingForbiddenException("Les réservations récurrentes sont réservées aux enseignants.");
        }
        if (request.untilDate().isBefore(request.firstDate())) {
            throw new InvalidBookingException("La date de fin doit être après la date de début.");
        }
        if (request.untilDate().isAfter(semesterEnd)) {
            throw new InvalidBookingException("La série ne peut pas dépasser la fin du semestre (" + semesterEnd + ").");
        }
        // le créneau de la première semaine est vérifié comme une réservation simple (horaires, dimanche, passé)
        checkSlot(request.firstDate().atTime(request.startTime()), request.firstDate().atTime(request.endTime()));
        long weeks = ChronoUnit.WEEKS.between(request.firstDate(), request.untilDate()) + 1;
        if (weeks > MAX_SERIES_WEEKS) {
            throw new InvalidBookingException("Une série compte au plus " + MAX_SERIES_WEEKS + " semaines.");
        }
    }

    /** Une date par semaine, même jour que firstDate, avec sa disponibilité. */
    private List<RecurringOccurrence> occurrences(Room room, RecurringBookingRequest request) {
        List<RecurringOccurrence> result = new ArrayList<>();
        for (LocalDate date = request.firstDate(); !date.isAfter(request.untilDate()); date = date.plusWeeks(1)) {
            LocalDateTime start = date.atTime(request.startTime());
            LocalDateTime end = date.atTime(request.endTime());
            if (closureAvailability.blocks(room.getId(), start, end)) {
                result.add(RecurringOccurrence.blocked(date, "Salle fermée sur ce créneau"));
            } else if (bookingRepository.existsOverlap(room.getId(), start, end, ACTIVE_STATUSES)) {
                result.add(RecurringOccurrence.blocked(date, "Salle déjà réservée sur ce créneau"));
            } else {
                result.add(RecurringOccurrence.free(date));
            }
        }
        return result;
    }

    // ---------------------------------------------------------------- SC-62 : confirmer sa présence

    @Transactional
    public BookingResponse checkIn(String email, Long bookingId) {
        User user = currentUser(email);
        Booking booking = lockOwnBooking(user, bookingId, "Vous ne pouvez confirmer que vos propres réservations.");
        if (booking.getStatus() != BookingStatus.CONFIRMED) {
            throw new InvalidBookingException("Seule une réservation confirmée peut être validée sur place.");
        }
        LocalDateTime now = LocalDateTime.now(clock);
        LocalDateTime opens = booking.getStartTime().minus(CHECK_IN_OPENS_BEFORE);
        LocalDateTime closes = booking.getStartTime().plus(CHECK_IN_CLOSES_AFTER);
        if (now.isBefore(opens) || now.isAfter(closes)) {
            throw new InvalidBookingException(
                    "La présence se confirme entre 10 minutes avant et 15 minutes après le début du créneau.");
        }
        if (booking.getCheckedInAt() == null) {
            booking.setCheckedInAt(now);
        }
        return BookingResponse.from(booking);
    }

    // ---------------------------------------------------------------- outils communs

    private Booking lockOwnBooking(User user, Long bookingId, String forbiddenMessage) {
        Booking booking = bookingRepository.findByIdForUpdate(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Réservation introuvable."));
        if (!booking.getUser().getId().equals(user.getId())) {
            throw new BookingForbiddenException(forbiddenMessage);
        }
        return booking;
    }

    private Room lockRoom(Long roomId) {
        return bookingRepository.findRoomForUpdate(roomId)
                .orElseThrow(() -> new ResourceNotFoundException("Salle introuvable."));
    }

    private Room lockActiveRoom(Long roomId) {
        Room room = lockRoom(roomId);
        requireActive(room);
        return room;
    }

    private void requireActive(Room room) {
        if (!room.isActive()) {
            throw new InvalidBookingException("Cette salle est désactivée et ne peut plus être réservée.");
        }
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
    private BookingStatus checkRoleRules(User user, Room room, LocalDateTime start, LocalDateTime end,
                                         boolean countQuota) {
        if (user.getRole() == Role.STUDENT) {
            if (room.getType() != RoomType.WORK) {
                throw new BookingForbiddenException("Les étudiants peuvent réserver uniquement les salles de travail.");
            }
            if (Duration.between(start, end).compareTo(STUDENT_MAX_DURATION) > 0) {
                throw new InvalidBookingException("Un étudiant peut réserver au plus 3 heures d'affilée.");
            }
            // countQuota = false quand on déplace une réservation : leur nombre ne change pas (SC-39)
            long upcoming = countQuota
                    ? bookingRepository.countUpcoming(user.getId(), LocalDateTime.now(clock), ACTIVE_STATUSES)
                    : 0;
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
