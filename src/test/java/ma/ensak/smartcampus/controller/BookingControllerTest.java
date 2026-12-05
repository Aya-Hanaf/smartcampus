package ma.ensak.smartcampus.controller;

import ma.ensak.smartcampus.config.JwtService;
import ma.ensak.smartcampus.model.Building;
import ma.ensak.smartcampus.model.Role;
import ma.ensak.smartcampus.model.Room;
import ma.ensak.smartcampus.model.RoomType;
import ma.ensak.smartcampus.model.User;
import ma.ensak.smartcampus.repository.BookingRepository;
import ma.ensak.smartcampus.repository.BuildingRepository;
import ma.ensak.smartcampus.repository.RoomRepository;
import ma.ensak.smartcampus.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Tests de SC-16 (réserver), SC-37 (chevauchements), SC-38 (mes réservations), SC-17 (annuler). */
@SpringBootTest
@AutoConfigureMockMvc
class BookingControllerTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private BookingRepository bookingRepository;
    @Autowired private BuildingRepository buildingRepository;
    @Autowired private RoomRepository roomRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;

    private User student;
    private User otherStudent;
    private User teacher;
    private Building building;
    private Room workRoom;
    private Room tdRoom;
    private Room amphi;
    /** Lundi prochain : toujours dans le futur et jamais un dimanche. */
    private LocalDate monday;

    @BeforeEach
    void setUp() {
        bookingRepository.deleteAll();
        student = user("etudiant.booking@ensak.ma", Role.STUDENT);
        otherStudent = user("etudiant2.booking@ensak.ma", Role.STUDENT);
        teacher = user("enseignant.booking@ensak.ma", Role.TEACHER);

        building = buildingRepository.save(new Building("Bâtiment Test", "TEST-BOOK", "ENSA Khouribga"));
        workRoom = roomRepository.save(new Room("Salle de travail T1", 8, RoomType.WORK, building));
        tdRoom = roomRepository.save(new Room("TD T1", 30, RoomType.TD, building));
        amphi = roomRepository.save(new Room("Amphi T1", 200, RoomType.AMPHITHEATER, building));

        monday = LocalDate.now().with(TemporalAdjusters.next(DayOfWeek.MONDAY));
    }

    @AfterEach
    void tearDown() {
        // les réservations référencent les salles et les utilisateurs : on les supprime d'abord
        bookingRepository.deleteAll();
        roomRepository.deleteAll(java.util.List.of(workRoom, tdRoom, amphi));
        buildingRepository.delete(building);
    }

    private User user(String email, Role role) {
        return userRepository.findByEmailIgnoreCase(email).orElseGet(() ->
                userRepository.save(new User(email, passwordEncoder.encode("MotDePasse-Test-123"), "Test", role)));
    }

    private String tokenOf(User user) {
        return "Bearer " + jwtService.generateToken(user);
    }

    private ResultActions book(User user, Room room, String day, String start, String end) throws Exception {
        return mockMvc.perform(post("/api/bookings")
                .header(HttpHeaders.AUTHORIZATION, tokenOf(user))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"roomId": %d, "start": "%sT%s", "end": "%sT%s"}
                        """.formatted(room.getId(), day, start, day, end)));
    }

    // ---------- SC-16 : réserver ----------

    @Test
    void studentBooksAWorkRoom() throws Exception {
        book(student, workRoom, monday.toString(), "10:00", "12:00")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.roomName").value("Salle de travail T1"))
                .andExpect(jsonPath("$.buildingName").value("Bâtiment Test"))
                .andExpect(jsonPath("$.status").value("CONFIRMED"));
    }

    @Test
    void bookingWithoutTokenReturns401() throws Exception {
        mockMvc.perform(post("/api/bookings").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void studentCannotBookATdRoom() throws Exception {
        book(student, tdRoom, monday.toString(), "10:00", "12:00").andExpect(status().isForbidden());
    }

    @Test
    void teacherAmphitheaterBookingIsPending() throws Exception {
        book(teacher, amphi, monday.toString(), "10:00", "12:00")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    void slotOutsideOpeningHoursIsRejected() throws Exception {
        book(teacher, tdRoom, monday.toString(), "18:00", "20:00").andExpect(status().isBadRequest());
    }

    @Test
    void sundayIsRejected() throws Exception {
        book(teacher, tdRoom, monday.minusDays(1).plusWeeks(1).toString(), "10:00", "12:00")
                .andExpect(status().isBadRequest());
    }

    @Test
    void endBeforeStartIsRejected() throws Exception {
        book(teacher, tdRoom, monday.toString(), "12:00", "10:00").andExpect(status().isBadRequest());
    }

    @Test
    void studentCannotBookMoreThanThreeHours() throws Exception {
        book(student, workRoom, monday.toString(), "08:00", "12:00").andExpect(status().isBadRequest());
    }

    @Test
    void unknownRoomReturns404() throws Exception {
        mockMvc.perform(post("/api/bookings")
                        .header(HttpHeaders.AUTHORIZATION, tokenOf(teacher))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"roomId": 999999, "start": "%sT10:00", "end": "%sT12:00"}
                                """.formatted(monday, monday)))
                .andExpect(status().isNotFound());
    }

    // ---------- SC-37 : pas de chevauchement ----------

    @Test
    void overlappingBookingReturns409() throws Exception {
        book(student, workRoom, monday.toString(), "10:00", "12:00").andExpect(status().isCreated());
        book(otherStudent, workRoom, monday.toString(), "11:00", "13:00")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    void backToBackBookingsAreAllowed() throws Exception {
        book(student, workRoom, monday.toString(), "10:00", "12:00").andExpect(status().isCreated());
        book(otherStudent, workRoom, monday.toString(), "12:00", "14:00").andExpect(status().isCreated());
    }

    @Test
    void sameSlotInAnotherRoomIsAllowed() throws Exception {
        book(teacher, tdRoom, monday.toString(), "10:00", "12:00").andExpect(status().isCreated());
        book(student, workRoom, monday.toString(), "10:00", "12:00").andExpect(status().isCreated());
    }

    // ---------- SC-38 : mes réservations ----------

    @Test
    void myBookingsListsOnlyMyOwnBookings() throws Exception {
        book(student, workRoom, monday.toString(), "10:00", "11:00").andExpect(status().isCreated());
        book(otherStudent, workRoom, monday.toString(), "14:00", "15:00").andExpect(status().isCreated());

        mockMvc.perform(get("/api/bookings/me").header(HttpHeaders.AUTHORIZATION, tokenOf(student)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].roomName").value("Salle de travail T1"));
    }

    // ---------- SC-17 : annuler ----------

    @Test
    void ownerCancelsAndTheSlotIsFreeAgain() throws Exception {
        String body = book(student, workRoom, monday.toString(), "10:00", "12:00")
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long id = Long.parseLong(body.replaceAll(".*\"id\":(\\d+).*", "$1"));

        mockMvc.perform(delete("/api/bookings/{id}", id).header(HttpHeaders.AUTHORIZATION, tokenOf(student)))
                .andExpect(status().isNoContent());

        // le créneau est de nouveau disponible
        book(otherStudent, workRoom, monday.toString(), "10:00", "12:00").andExpect(status().isCreated());
    }

    @Test
    void cannotCancelSomeoneElsesBooking() throws Exception {
        String body = book(student, workRoom, monday.toString(), "10:00", "12:00")
                .andReturn().getResponse().getContentAsString();
        long id = Long.parseLong(body.replaceAll(".*\"id\":(\\d+).*", "$1"));

        mockMvc.perform(delete("/api/bookings/{id}", id).header(HttpHeaders.AUTHORIZATION, tokenOf(otherStudent)))
                .andExpect(status().isForbidden());
    }
}
