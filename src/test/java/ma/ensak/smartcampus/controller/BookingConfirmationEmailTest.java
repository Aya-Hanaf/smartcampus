package ma.ensak.smartcampus.controller;

import ma.ensak.smartcampus.config.JwtService;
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
import ma.ensak.smartcampus.service.BookingConfirmationListener;
import ma.ensak.smartcampus.service.BookingConfirmedEvent;
import ma.ensak.smartcampus.service.BookingNotifier;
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
import org.springframework.test.web.servlet.ResultActions;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Tests de SC-45 : e-mail de confirmation de réservation. */
@SpringBootTest(properties = "app.mail.retry-delay-ms=0")   // pas d'attente entre les tentatives dans les tests
@AutoConfigureMockMvc
class BookingConfirmationEmailTest {

    private static final String EMAIL = "etudiant.resa@ensak.ma";
    private static final String PASSWORD = "MotDePasse-Test-123";

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private BookingRepository bookingRepository;
    @Autowired private RoomRepository roomRepository;
    @Autowired private BuildingRepository buildingRepository;
    @Autowired private AuditEventRepository auditEventRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;

    // remplace l'envoi réel : on lit l'e-mail « envoyé » et on peut simuler des pannes
    @MockitoBean private BookingNotifier notifier;

    private String session;
    private Room workRoom;
    private LocalDate day;

    @BeforeEach
    void setUp() {
        cleanDatabase();
        User user = userRepository.save(new User(EMAIL, passwordEncoder.encode(PASSWORD), "Étudiant Résa", Role.STUDENT));
        session = "Bearer " + jwtService.generateToken(user);
        workRoom = roomRepository.findAll().stream()
                .filter(room -> room.getType() == RoomType.WORK)
                .findFirst()
                .orElseThrow();
        day = nextOpenDay(LocalDate.now().plusDays(10));
    }

    // les réservations référencent les utilisateurs : on les supprime pour ne pas gêner les autres classes
    @AfterEach
    void cleanDatabase() {
        bookingRepository.deleteAll();
        auditEventRepository.deleteAll();
        userRepository.deleteAll();
    }

    private static LocalDate nextOpenDay(LocalDate date) {
        return date.getDayOfWeek() == DayOfWeek.SUNDAY ? date.plusDays(1) : date;
    }

    private ResultActions book(LocalDate date) throws Exception {
        return mockMvc.perform(post("/api/bookings")
                .header(HttpHeaders.AUTHORIZATION, session)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"roomId": %d, "start": "%s", "end": "%s"}
                        """.formatted(workRoom.getId(), date.atTime(10, 0), date.atTime(11, 0))));
    }

    // Critère 1 : l'e-mail contient la salle, le bâtiment, la date, l'horaire et un lien d'annulation
    @Test
    void confirmedBookingSendsEmailWithAllDetails() throws Exception {
        book(day).andExpect(status().isCreated());

        ArgumentCaptor<BookingConfirmedEvent> sent = ArgumentCaptor.forClass(BookingConfirmedEvent.class);
        verify(notifier, timeout(3000)).sendBookingConfirmation(sent.capture());
        BookingConfirmedEvent email = sent.getValue();

        Booking booking = bookingRepository.findAll().get(0);
        assertThat(email.email()).isEqualTo(EMAIL);
        assertThat(email.roomName()).isEqualTo(workRoom.getName());
        assertThat(buildingRepository.findAll()).extracting(Building::getName).contains(email.buildingName());
        assertThat(email.date()).isEqualTo(day);
        assertThat(email.start()).isEqualTo(LocalTime.of(10, 0));
        assertThat(email.end()).isEqualTo(LocalTime.of(11, 0));
        assertThat(email.cancelLink()).isEqualTo("http://localhost:5173/my-bookings?cancel=" + booking.getId());
    }

    // Critère 2 : un échec d'envoi n'annule pas la réservation, il est retenté
    @Test
    void failedSendIsRetriedAndBookingStaysConfirmed() throws Exception {
        doThrow(new MailSendException("serveur SMTP indisponible"))
                .doThrow(new MailSendException("serveur SMTP indisponible"))
                .doNothing()
                .when(notifier).sendBookingConfirmation(any());

        book(day).andExpect(status().isCreated());

        // 2 échecs puis 1 succès = 3 tentatives
        verify(notifier, timeout(3000).times(3)).sendBookingConfirmation(any());
        assertThat(bookingRepository.findAll())
                .singleElement()
                .extracting(Booking::getStatus)
                .isEqualTo(BookingStatus.CONFIRMED);
    }

    @Test
    void bookingStaysConfirmedEvenIfAllAttemptsFail() throws Exception {
        doThrow(new MailSendException("serveur SMTP indisponible"))
                .when(notifier).sendBookingConfirmation(any());

        book(day).andExpect(status().isCreated());

        verify(notifier, timeout(3000).times(BookingConfirmationListener.MAX_ATTEMPTS))
                .sendBookingConfirmation(any());
        List<Booking> bookings = bookingRepository.findAll();
        assertThat(bookings).hasSize(1);
        assertThat(bookings.get(0).getStatus()).isEqualTo(BookingStatus.CONFIRMED);
    }

    @Test
    void refusedBookingSendsNoEmail() throws Exception {
        doNothing().when(notifier).sendBookingConfirmation(any());

        book(LocalDate.now().minusDays(1)).andExpect(status().isBadRequest());   // créneau passé

        verify(notifier, after(500).never()).sendBookingConfirmation(any());
    }
}