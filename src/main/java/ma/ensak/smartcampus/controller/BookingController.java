package ma.ensak.smartcampus.controller;

import jakarta.validation.Valid;
import ma.ensak.smartcampus.dto.BookingRequest;
import ma.ensak.smartcampus.dto.BookingResponse;
import ma.ensak.smartcampus.dto.RecurringBookingRequest;
import ma.ensak.smartcampus.dto.RecurringBookingResponse;
import ma.ensak.smartcampus.dto.RecurringOccurrence;
import ma.ensak.smartcampus.dto.RescheduleRequest;
import ma.ensak.smartcampus.service.BookingCalendarService;
import ma.ensak.smartcampus.service.BookingService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/** API des réservations. Toutes les routes exigent un jeton JWT ; l'utilisateur vient toujours du jeton. */
@RestController
@RequestMapping("/api/bookings")
public class BookingController {

    private static final MediaType TEXT_CALENDAR = MediaType.parseMediaType("text/calendar;charset=UTF-8");

    private final BookingService bookingService;
    private final BookingCalendarService calendarService;

    public BookingController(BookingService bookingService, BookingCalendarService calendarService) {
        this.bookingService = bookingService;
        this.calendarService = calendarService;
    }

    /** SC-16 : réserver. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BookingResponse create(@AuthenticationPrincipal UserDetails principal,
                                  @Valid @RequestBody BookingRequest request) {
        return bookingService.create(principal.getUsername(), request);
    }

    /** SC-38 : mes réservations. */
    @GetMapping("/me")
    public List<BookingResponse> myBookings(@AuthenticationPrincipal UserDetails principal) {
        return bookingService.myBookings(principal.getUsername());
    }

    /** SC-63 : mes réservations à venir au format .ics (Google Agenda, Outlook). */
    @GetMapping("/me.ics")
    public ResponseEntity<String> myBookingsCalendar(@AuthenticationPrincipal UserDetails principal) {
        return ResponseEntity.ok()
                .contentType(TEXT_CALENDAR)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"smartcampus-reservations.ics\"")
                .body(calendarService.exportForUser(principal.getUsername()));
    }

    /** SC-39 : déplacer une réservation sur un autre créneau. */
    @PutMapping("/{id}")
    public BookingResponse reschedule(@AuthenticationPrincipal UserDetails principal, @PathVariable Long id,
                                      @Valid @RequestBody RescheduleRequest request) {
        return bookingService.reschedule(principal.getUsername(), id, request);
    }

    /** SC-17 : annuler une réservation (une séance seule, même si elle fait partie d'une série). */
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancel(@AuthenticationPrincipal UserDetails principal, @PathVariable Long id) {
        bookingService.cancel(principal.getUsername(), id);
    }

    /** SC-62 : confirmer sa présence (de 10 min avant à 15 min après le début). */
    @PostMapping("/{id}/check-in")
    public BookingResponse checkIn(@AuthenticationPrincipal UserDetails principal, @PathVariable Long id) {
        return bookingService.checkIn(principal.getUsername(), id);
    }

    /** SC-40 : voir, avant de valider, les semaines libres et celles en conflit. */
    @PostMapping("/recurring/preview")
    public List<RecurringOccurrence> previewSeries(@AuthenticationPrincipal UserDetails principal,
                                                   @Valid @RequestBody RecurringBookingRequest request) {
        return bookingService.previewSeries(principal.getUsername(), request);
    }

    /** SC-40 : créer la série ; les semaines en conflit sont ignorées et renvoyées dans "skipped". */
    @PostMapping("/recurring")
    @ResponseStatus(HttpStatus.CREATED)
    public RecurringBookingResponse createSeries(@AuthenticationPrincipal UserDetails principal,
                                                 @Valid @RequestBody RecurringBookingRequest request) {
        return bookingService.createSeries(principal.getUsername(), request);
    }

    /** SC-40 : annuler toutes les séances à venir d'une série. */
    @DeleteMapping("/series/{seriesId}")
    public Map<String, Integer> cancelSeries(@AuthenticationPrincipal UserDetails principal,
                                             @PathVariable String seriesId) {
        return Map.of("cancelled", bookingService.cancelSeries(principal.getUsername(), seriesId));
    }
}
