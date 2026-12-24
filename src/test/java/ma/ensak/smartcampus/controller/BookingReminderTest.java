package ma.ensak.smartcampus.controller;

import ma.ensak.smartcampus.config.JwtService;
import ma.ensak.smartcampus.model.Booking;
import ma.ensak.smartcampus.model.BookingStatus;
import ma.ensak.smartcampus.model.Role;
import ma.ensak.smartcampus.model.Room;
import ma.ensak.smartcampus.model.RoomType;
import ma.ensak.smartcampus.model.User;
import ma.ensak.smartcampus.repository.AuditEventRepository;
import ma.ensak.smartcampus.repository.BookingRepository;
import ma.ensak.smartcampus.repository.RoomRepository;
import ma.ensak.smartcampus.repository.UserRepository;
import ma.ensak.smartcampus.service.BookingNotifier;
import ma.ensak.smartcampus.service.BookingReminder;
import ma.ensak.smartcampus.service.BookingReminderService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mail.MailSendException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Duration;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Tests de SC-46 : rappel une heure avant le créneau. */
@SpringBootTest(properties = "app.reminders.enabled=false")   // le planificateur ne tourne pas pendant les tests
@AutoConfigureMockMvc
class BookingReminderTest {

    private static final String EMAIL = "etudiant.rappel@ensak.ma";

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private BookingRepository bookingRepository;
    @Autowired private RoomRepository roomRepository;
    @Autowired private AuditEventRepository auditEventRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;
    @Autowired private BookingReminderService reminderService;

    @MockitoBean private BookingNotifier notifier;

    private User user;
    private String session;
    private Room room;

    @BeforeEach
    void setUp() {
        cleanDatabase();
        user = userRepository.save(new User(EMAIL, passwordEncoder.encode("MotDePasse-Test-123"),
                "Étudiant Rappel", Role.STUDENT));
        session = "Bearer " + jwtService.generateToken(user);
        room = roomRepository.findAll().stream()
                .filter(r -> r.getType() == RoomType.WORK)
                .findFirst()
                .orElseThrow();
    }

    @AfterEach
    void cleanDatabase() {
        bookingRepository.deleteAll();
        auditEventRepository.deleteAll();
        userRepository.deleteAll();
    }

    private Booking bookingStartingIn(Duration delay, BookingStatus status) {
        LocalDateTime start = LocalDateTime.now().plus(delay);
        return bookingRepository.save(new Booking(user, room, start, start.plusHours(1), status));
    }

    // Critère 1 : un rappel est envoyé une heure avant le début
    @Test
    void reminderIsSentForBookingStartingWithinOneHour() {
        Booking booking = bookingStartingIn(Duration.ofMinutes(30), BookingStatus.CONFIRMED);

        assertThat(reminderService.sendDueReminders()).isEqualTo(1);

        ArgumentCaptor<BookingReminder> sent = ArgumentCaptor.forClass(BookingReminder.class);
        verify(notifier).sendBookingReminder(sent.capture());
        assertThat(sent.getValue().bookingId()).isEqualTo(booking.getId());
        assertThat(sent.getValue().email()).isEqualTo(EMAIL);
        assertThat(sent.getValue().roomName()).isEqualTo(room.getName());
        assertThat(sent.getValue().buildingName()).isNotBlank();
        assertThat(sent.getValue().cancelLink()).endsWith("/my-bookings?cancel=" + booking.getId());
        assertThat(bookingRepository.findById(booking.getId()).orElseThrow().getReminderSentAt()).isNotNull();
    }

    // Critère 1 : une seule fois par réservation
    @Test
    void reminderIsSentOnlyOnce() {
        bookingStartingIn(Duration.ofMinutes(30), BookingStatus.CONFIRMED);

        reminderService.sendDueReminders();
        reminderService.sendDueReminders();
        reminderService.sendDueReminders();

        verify(notifier, times(1)).sendBookingReminder(any());
    }

    @Test
    void noReminderYetForBookingStartingInMoreThanOneHour() {
        bookingStartingIn(Duration.ofHours(3), BookingStatus.CONFIRMED);

        assertThat(reminderService.sendDueReminders()).isZero();
        verify(notifier, never()).sendBookingReminder(any());
    }

    @Test
    void noReminderForBookingThatHasAlreadyStarted() {
        bookingStartingIn(Duration.ofMinutes(-10), BookingStatus.CONFIRMED);

        reminderService.sendDueReminders();
        verify(notifier, never()).sendBookingReminder(any());
    }

    // Critère 2 : aucun rappel pour une réservation annulée
    @Test
    void noReminderForCancelledBooking() {
        bookingStartingIn(Duration.ofMinutes(30), BookingStatus.CANCELLED);

        reminderService.sendDueReminders();
        verify(notifier, never()).sendBookingReminder(any());
    }

    // Critère 3 : l'utilisateur peut désactiver les rappels dans ses préférences
    @Test
    void userCanDisableRemindersInPreferences() throws Exception {
        mockMvc.perform(get("/api/users/me/preferences").header(HttpHeaders.AUTHORIZATION, session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bookingReminders").value(true));   // activés par défaut

        mockMvc.perform(put("/api/users/me/preferences")
                        .header(HttpHeaders.AUTHORIZATION, session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"bookingReminders": false}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bookingReminders").value(false));

        bookingStartingIn(Duration.ofMinutes(30), BookingStatus.CONFIRMED);
        reminderService.sendDueReminders();

        verify(notifier, never()).sendBookingReminder(any());
    }

    @Test
    void preferencesRequireAValue() throws Exception {
        mockMvc.perform(put("/api/users/me/preferences")
                        .header(HttpHeaders.AUTHORIZATION, session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    // un échec d'envoi n'empêche pas le rappel : il est retenté au passage suivant
    @Test
    void failedReminderIsRetriedOnNextRun() {
        Booking booking = bookingStartingIn(Duration.ofMinutes(30), BookingStatus.CONFIRMED);
        doThrow(new MailSendException("serveur SMTP indisponible"))
                .doNothing()
                .when(notifier).sendBookingReminder(any());

        assertThat(reminderService.sendDueReminders()).isZero();
        assertThat(bookingRepository.findById(booking.getId()).orElseThrow().getReminderSentAt()).isNull();

        assertThat(reminderService.sendDueReminders()).isEqualTo(1);
        verify(notifier, times(2)).sendBookingReminder(any());
        assertThat(bookingRepository.findById(booking.getId()).orElseThrow().getReminderSentAt()).isNotNull();
    }
}