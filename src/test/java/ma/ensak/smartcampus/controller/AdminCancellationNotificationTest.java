package ma.ensak.smartcampus.controller;

import ma.ensak.smartcampus.exception.InvalidRequestException;
import ma.ensak.smartcampus.model.Booking;
import ma.ensak.smartcampus.model.BookingStatus;
import ma.ensak.smartcampus.model.Building;
import ma.ensak.smartcampus.model.Role;
import ma.ensak.smartcampus.model.Room;
import ma.ensak.smartcampus.model.RoomType;
import ma.ensak.smartcampus.model.User;
import ma.ensak.smartcampus.repository.AuditEventRepository;
import ma.ensak.smartcampus.repository.BookingRepository;
import ma.ensak.smartcampus.repository.BuildingRepository;
import ma.ensak.smartcampus.repository.RoomRepository;
import ma.ensak.smartcampus.repository.UserRepository;
import ma.ensak.smartcampus.service.AdminBookingNotificationService;
import ma.ensak.smartcampus.service.AdminCancellationNotice;
import ma.ensak.smartcampus.service.AlternativeRoom;
import ma.ensak.smartcampus.service.BookingNotifier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mail.MailSendException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

/** Tests de SC-47 : être prévenu quand l'administration annule ou refuse sa réservation. */
@SpringBootTest(properties = {"app.mail.retry-delay-ms=0", "app.reminders.enabled=false"})
class AdminCancellationNotificationTest {

    private static final String EMAIL = "etudiant.annule@ensak.ma";

    @Autowired private AdminBookingNotificationService notificationService;
    @Autowired private UserRepository userRepository;
    @Autowired private BookingRepository bookingRepository;
    @Autowired private RoomRepository roomRepository;
    @Autowired private BuildingRepository buildingRepository;
    @Autowired private AuditEventRepository auditEventRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    @MockitoBean private BookingNotifier notifier;

    private final List<Room> createdRooms = new ArrayList<>();
    private Building building;
    private User user;
    private Booking cancelledBooking;

    @BeforeEach
    void setUp() {
        cleanDatabase();
        user = userRepository.save(new User(EMAIL, passwordEncoder.encode("MotDePasse-Test-123"),
                "Étudiant Annulé", Role.STUDENT));
        building = buildingRepository.save(new Building("Bâtiment Notif", "NOTIF-TEST", "Campus ENSAK"));

        Room original = room("Originale", 20, RoomType.WORK);
        room("Alt A", 20, RoomType.WORK);          // proposée (1re : même capacité)
        room("Alt B", 25, RoomType.WORK);          // proposée (2e)
        room("Alt C", 30, RoomType.WORK);          // proposée (3e)
        room("Alt D", 40, RoomType.WORK);          // libre mais au-delà des 3 premières
        room("Trop petite", 10, RoomType.WORK);    // exclue : capacité insuffisante
        room("Amphi", 100, RoomType.AMPHITHEATER); // exclue : autre type
        Room busy = room("Occupée", 20, RoomType.WORK);   // exclue : déjà réservée sur le créneau

        LocalDate day = nextOpenDay(LocalDate.now().plusDays(10));
        LocalDateTime start = day.atTime(10, 0);
        LocalDateTime end = day.atTime(12, 0);
        bookingRepository.save(new Booking(user, busy, start, end, BookingStatus.CONFIRMED));
        // l'administration a déjà passé la réservation à CANCELLED avant d'appeler le service
        cancelledBooking = bookingRepository.save(new Booking(user, original, start, end, BookingStatus.CANCELLED));
    }

    @AfterEach
    void cleanDatabase() {
        bookingRepository.deleteAll();
        roomRepository.deleteAll(createdRooms);
        createdRooms.clear();
        if (building != null) {
            buildingRepository.deleteById(building.getId());
            building = null;
        }
        auditEventRepository.deleteAll();
        userRepository.deleteAll();
    }

    private Room room(String name, int capacity, RoomType type) {
        Room room = roomRepository.save(new Room(name, capacity, type, building));
        createdRooms.add(room);
        return room;
    }

    private static LocalDate nextOpenDay(LocalDate date) {
        return date.getDayOfWeek() == DayOfWeek.SUNDAY ? date.plusDays(1) : date;
    }

    private AdminCancellationNotice sentNotice() {
        ArgumentCaptor<AdminCancellationNotice> sent = ArgumentCaptor.forClass(AdminCancellationNotice.class);
        verify(notifier, timeout(3000)).sendAdminCancellation(sent.capture());
        return sent.getValue();
    }

    // Critère 1 : l'e-mail indique le motif de l'annulation
    @Test
    void cancellationEmailContainsTheReason() {
        notificationService.notifyCancelledByAdmin(cancelledBooking.getId(), "  Salle réquisitionnée pour un examen  ");

        AdminCancellationNotice notice = sentNotice();
        assertThat(notice.email()).isEqualTo(EMAIL);
        assertThat(notice.decision()).isEqualTo(AdminCancellationNotice.Decision.CANCELLED);
        assertThat(notice.reason()).isEqualTo("Salle réquisitionnée pour un examen");
        assertThat(notice.roomName()).isEqualTo("Originale");
        assertThat(notice.buildingName()).isEqualTo("Bâtiment Notif");
    }

    // Critère 1 : même chose pour un refus
    @Test
    void refusalEmailContainsTheReason() {
        notificationService.notifyRefusedByAdmin(cancelledBooking.getId(), "Créneau réservé au jury");

        AdminCancellationNotice notice = sentNotice();
        assertThat(notice.decision()).isEqualTo(AdminCancellationNotice.Decision.REFUSED);
        assertThat(notice.reason()).isEqualTo("Créneau réservé au jury");
    }

    // Critère 2 : jusqu'à trois salles libres équivalentes sur le même créneau
    @Test
    void proposesUpToThreeEquivalentFreeRooms() {
        notificationService.notifyCancelledByAdmin(cancelledBooking.getId(), "Travaux");

        List<AlternativeRoom> alternatives = sentNotice().alternatives();
        assertThat(alternatives)
                .extracting(AlternativeRoom::name)
                .containsExactly("Alt A", "Alt B", "Alt C");
        assertThat(alternatives)
                .extracting(AlternativeRoom::name)
                .doesNotContain("Originale", "Trop petite", "Amphi", "Occupée");
    }

    @Test
    void reasonIsRequired() {
        assertThatThrownBy(() -> notificationService.notifyCancelledByAdmin(cancelledBooking.getId(), "   "))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessage(AdminBookingNotificationService.REASON_REQUIRED);

        verify(notifier, after(500).never()).sendAdminCancellation(any());
    }

    // comme pour SC-45 : un échec d'envoi est journalisé et retenté
    @Test
    void failedSendIsRetried() {
        doThrow(new MailSendException("serveur SMTP indisponible"))
                .doNothing()
                .when(notifier).sendAdminCancellation(any());

        notificationService.notifyCancelledByAdmin(cancelledBooking.getId(), "Travaux");

        verify(notifier, timeout(3000).times(2)).sendAdminCancellation(any());
    }
}