package ma.ensak.smartcampus.controller;

import ma.ensak.smartcampus.config.JwtService;
import ma.ensak.smartcampus.model.Booking;
import ma.ensak.smartcampus.model.BookingStatus;
import ma.ensak.smartcampus.model.Notification;
import ma.ensak.smartcampus.model.NotificationType;
import ma.ensak.smartcampus.model.Role;
import ma.ensak.smartcampus.model.Room;
import ma.ensak.smartcampus.model.RoomType;
import ma.ensak.smartcampus.model.User;
import ma.ensak.smartcampus.repository.AuditEventRepository;
import ma.ensak.smartcampus.repository.BookingRepository;
import ma.ensak.smartcampus.repository.NotificationRepository;
import ma.ensak.smartcampus.repository.RoomRepository;
import ma.ensak.smartcampus.repository.UserRepository;
import ma.ensak.smartcampus.service.AdminBookingNotificationService;
import ma.ensak.smartcampus.service.BookingNotifier;
import ma.ensak.smartcampus.service.BookingReminderService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Tests de SC-64 : notifications dans l'application (icône cloche). */
@SpringBootTest(properties = {"app.mail.retry-delay-ms=0", "app.reminders.enabled=false"})
@AutoConfigureMockMvc
class NotificationTest {

    private static final String ALICE = "alice.notif@ensak.ma";
    private static final String BOB = "bob.notif@ensak.ma";

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private BookingRepository bookingRepository;
    @Autowired private RoomRepository roomRepository;
    @Autowired private NotificationRepository notificationRepository;
    @Autowired private AuditEventRepository auditEventRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;
    @Autowired private BookingReminderService reminderService;
    @Autowired private AdminBookingNotificationService adminNotificationService;

    // les e-mails ne nous intéressent pas ici : seulement les notifications
    @MockitoBean private BookingNotifier notifier;

    private User alice;
    private User bob;
    private String aliceSession;
    private Room room;

    @BeforeEach
    void setUp() {
        cleanDatabase();
        alice = userRepository.save(new User(ALICE, passwordEncoder.encode("MotDePasse-Test-123"), "Alice", Role.STUDENT));
        bob = userRepository.save(new User(BOB, passwordEncoder.encode("MotDePasse-Test-123"), "Bob", Role.STUDENT));
        aliceSession = "Bearer " + jwtService.generateToken(alice);
        room = roomRepository.findAll().stream()
                .filter(r -> r.getType() == RoomType.WORK)
                .findFirst()
                .orElseThrow();
    }

    @AfterEach
    void cleanDatabase() {
        notificationRepository.deleteAll();
        bookingRepository.deleteAll();
        auditEventRepository.deleteAll();
        userRepository.deleteAll();
    }

    private Booking booking(User user, Duration startsIn, BookingStatus status) {
        LocalDateTime start = LocalDateTime.now().plus(startsIn);
        return bookingRepository.save(new Booking(user, room, start, start.plusHours(1), status));
    }

    private List<Notification> notificationsOf(User user) {
        return notificationRepository.findByUserIdOrderByCreatedAtDescIdDesc(user.getId());
    }

    // Critère 3 : SC-45 (réservation confirmée) crée une notification
    @Test
    void confirmedBookingCreatesNotification() throws Exception {
        LocalDate day = LocalDate.now().plusDays(10);
        if (day.getDayOfWeek() == DayOfWeek.SUNDAY) {
            day = day.plusDays(1);
        }
        mockMvc.perform(post("/api/bookings")
                        .header(HttpHeaders.AUTHORIZATION, aliceSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"roomId": %d, "start": "%s", "end": "%s"}
                                """.formatted(room.getId(), day.atTime(10, 0), day.atTime(11, 0))))
                .andExpect(status().isCreated());

        assertThat(notificationsOf(alice))
                .singleElement()
                .satisfies(n -> {
                    assertThat(n.getType()).isEqualTo(NotificationType.BOOKING_CONFIRMED);
                    assertThat(n.isRead()).isFalse();
                    assertThat(n.getMessage()).contains(room.getName());
                });
    }

    // Critère 3 : SC-46 (rappel) crée une notification, une seule fois
    @Test
    void reminderCreatesNotificationOnlyOnce() {
        booking(alice, Duration.ofMinutes(30), BookingStatus.CONFIRMED);

        reminderService.sendDueReminders();
        reminderService.sendDueReminders();

        assertThat(notificationsOf(alice))
                .singleElement()
                .extracting(Notification::getType)
                .isEqualTo(NotificationType.BOOKING_REMINDER);
    }

    // Critère 3 : SC-47 (annulation / refus par l'administration) crée une notification avec le motif
    @Test
    void adminCancellationCreatesNotificationWithReason() {
        Booking booking = booking(alice, Duration.ofDays(5), BookingStatus.CANCELLED);

        adminNotificationService.notifyCancelledByAdmin(booking.getId(), "Salle réquisitionnée");

        assertThat(notificationsOf(alice))
                .singleElement()
                .satisfies(n -> {
                    assertThat(n.getType()).isEqualTo(NotificationType.BOOKING_CANCELLED_BY_ADMIN);
                    assertThat(n.getMessage()).contains("Motif : Salle réquisitionnée");
                    assertThat(n.getBookingId()).isEqualTo(booking.getId());
                });
    }

    // Critère 1 : le nombre de non lues (badge de la cloche)
    @Test
    void listShowsUnreadCountAndNewestFirst() throws Exception {
        Booking first = booking(alice, Duration.ofDays(5), BookingStatus.CANCELLED);
        Booking second = booking(alice, Duration.ofDays(6), BookingStatus.CANCELLED);
        adminNotificationService.notifyCancelledByAdmin(first.getId(), "Travaux");
        adminNotificationService.notifyRefusedByAdmin(second.getId(), "Jury");

        mockMvc.perform(get("/api/notifications/me").header(HttpHeaders.AUTHORIZATION, aliceSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unreadCount").value(2))
                .andExpect(jsonPath("$.notifications.length()").value(2))
                .andExpect(jsonPath("$.notifications[0].type").value("BOOKING_REFUSED_BY_ADMIN"))
                .andExpect(jsonPath("$.notifications[0].read").value(false));
    }

    // Critère 2 : marquer des notifications comme lues
    @Test
    void markSelectedNotificationsAsRead() throws Exception {
        adminNotificationService.notifyCancelledByAdmin(booking(alice, Duration.ofDays(5), BookingStatus.CANCELLED).getId(), "A");
        adminNotificationService.notifyCancelledByAdmin(booking(alice, Duration.ofDays(6), BookingStatus.CANCELLED).getId(), "B");
        Long firstId = notificationsOf(alice).get(1).getId();

        mockMvc.perform(patch("/api/notifications/me")
                        .header(HttpHeaders.AUTHORIZATION, aliceSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"ids": [%d]}
                                """.formatted(firstId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unreadCount").value(1));
    }

    @Test
    void patchWithoutBodyMarksEverythingAsRead() throws Exception {
        adminNotificationService.notifyCancelledByAdmin(booking(alice, Duration.ofDays(5), BookingStatus.CANCELLED).getId(), "A");
        adminNotificationService.notifyCancelledByAdmin(booking(alice, Duration.ofDays(6), BookingStatus.CANCELLED).getId(), "B");

        mockMvc.perform(patch("/api/notifications/me").header(HttpHeaders.AUTHORIZATION, aliceSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unreadCount").value(0));

        assertThat(notificationsOf(alice)).allMatch(Notification::isRead);
    }

    // sécurité : on ne voit et on ne modifie que ses propres notifications
    @Test
    void usersOnlySeeAndUpdateTheirOwnNotifications() throws Exception {
        adminNotificationService.notifyCancelledByAdmin(booking(bob, Duration.ofDays(5), BookingStatus.CANCELLED).getId(), "Bob");
        Long bobNotificationId = notificationsOf(bob).get(0).getId();

        mockMvc.perform(get("/api/notifications/me").header(HttpHeaders.AUTHORIZATION, aliceSession))
                .andExpect(jsonPath("$.unreadCount").value(0))
                .andExpect(jsonPath("$.notifications.length()").value(0));

        mockMvc.perform(patch("/api/notifications/me")
                        .header(HttpHeaders.AUTHORIZATION, aliceSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"ids": [%d]}
                                """.formatted(bobNotificationId)))
                .andExpect(status().isOk());

        assertThat(notificationRepository.findById(bobNotificationId).orElseThrow().isRead()).isFalse();
    }

    @Test
    void notificationRoutesRequireAToken() throws Exception {
        mockMvc.perform(get("/api/notifications/me")).andExpect(status().isUnauthorized());
        mockMvc.perform(patch("/api/notifications/me")).andExpect(status().isUnauthorized());
    }
}