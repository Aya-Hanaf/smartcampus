package ma.ensak.smartcampus.controller;

import ma.ensak.smartcampus.config.JwtService;
import ma.ensak.smartcampus.model.Booking;
import ma.ensak.smartcampus.model.BookingStatus;
import ma.ensak.smartcampus.model.Building;
import ma.ensak.smartcampus.model.Role;
import ma.ensak.smartcampus.model.Room;
import ma.ensak.smartcampus.model.RoomType;
import ma.ensak.smartcampus.model.User;
import ma.ensak.smartcampus.repository.BookingRepository;
import ma.ensak.smartcampus.repository.BuildingRepository;
import ma.ensak.smartcampus.repository.NotificationRepository;
import ma.ensak.smartcampus.repository.RoomRepository;
import ma.ensak.smartcampus.repository.UserRepository;
import ma.ensak.smartcampus.service.BookingReleaseService;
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

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.TemporalAdjusters;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Tests de SC-39 (déplacer), SC-40 (série hebdomadaire), SC-62 (présence / libération), SC-63 (export .ics). */
@SpringBootTest(properties = {
        "app.bookings.auto-release.enabled=false",   // on appelle la libération à la main
        "app.reminders.enabled=false",
        "app.semester-end=2099-12-31"
})
@AutoConfigureMockMvc
class BookingFeaturesTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private BookingRepository bookingRepository;
    @Autowired private BuildingRepository buildingRepository;
    @Autowired private RoomRepository roomRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private NotificationRepository notificationRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;
    @Autowired private BookingReleaseService releaseService;

    private User student;
    private User otherStudent;
    private User teacher;
    private Building building;
    private Room workRoom;
    private Room tdRoom;
    private LocalDate monday;

    @BeforeEach
    void setUp() {
        notificationRepository.deleteAll();
        bookingRepository.deleteAll();
        student = user("etudiant.v2@ensak.ma", Role.STUDENT);
        otherStudent = user("etudiant2.v2@ensak.ma", Role.STUDENT);
        teacher = user("enseignant.v2@ensak.ma", Role.TEACHER);
        building = buildingRepository.save(new Building("Bâtiment V2", "TEST-V2", "ENSA Khouribga"));
        workRoom = roomRepository.save(new Room("Salle de travail V2", 8, RoomType.WORK, building));
        tdRoom = roomRepository.save(new Room("TD V2", 30, RoomType.TD, building));
        monday = LocalDate.now().with(TemporalAdjusters.next(DayOfWeek.MONDAY));
    }

    @AfterEach
    void tearDown() {
        notificationRepository.deleteAll();
        bookingRepository.deleteAll();
        roomRepository.deleteAll(List.of(workRoom, tdRoom));
        buildingRepository.delete(building);
    }

    private User user(String email, Role role) {
        return userRepository.findByEmailIgnoreCase(email).orElseGet(() ->
                userRepository.save(new User(email, passwordEncoder.encode("MotDePasse-Test-123"), "Test V2", role)));
    }

    private String tokenOf(User user) {
        return "Bearer " + jwtService.generateToken(user);
    }

    /** Enregistre directement en base (sans les règles), pour préparer un cas de test. */
    private Booking saved(User user, Room room, LocalDateTime start, LocalDateTime end, BookingStatus status) {
        return bookingRepository.save(new Booking(user, room, start, end, status));
    }

    private LocalDateTime at(LocalDate day, int hour) {
        return day.atTime(LocalTime.of(hour, 0));
    }

    // ---------------------------------------------------------------- SC-39 : déplacer

    @Test
    void ownerMovesBookingToAFreeSlot() throws Exception {
        Booking booking = saved(student, workRoom, at(monday, 10), at(monday, 12), BookingStatus.CONFIRMED);

        mockMvc.perform(put("/api/bookings/{id}", booking.getId())
                        .header(HttpHeaders.AUTHORIZATION, tokenOf(student))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"start\": \"%sT14:00\", \"end\": \"%sT16:00\"}".formatted(monday, monday)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.start").value(monday + "T14:00:00"));
    }

    @Test
    void movingOntoATakenSlotReturns409AndKeepsTheOldBooking() throws Exception {
        Booking booking = saved(student, workRoom, at(monday, 10), at(monday, 12), BookingStatus.CONFIRMED);
        saved(otherStudent, workRoom, at(monday, 14), at(monday, 16), BookingStatus.CONFIRMED);

        mockMvc.perform(put("/api/bookings/{id}", booking.getId())
                        .header(HttpHeaders.AUTHORIZATION, tokenOf(student))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"start\": \"%sT15:00\", \"end\": \"%sT17:00\"}".formatted(monday, monday)))
                .andExpect(status().isConflict());

        assertThat(bookingRepository.findById(booking.getId()).orElseThrow().getStartTime()).isEqualTo(at(monday, 10));
    }

    @Test
    void movingAPartlyOverlappingSlotOfItselfIsAllowed() throws Exception {
        Booking booking = saved(student, workRoom, at(monday, 10), at(monday, 12), BookingStatus.CONFIRMED);

        mockMvc.perform(put("/api/bookings/{id}", booking.getId())
                        .header(HttpHeaders.AUTHORIZATION, tokenOf(student))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"start\": \"%sT11:00\", \"end\": \"%sT13:00\"}".formatted(monday, monday)))
                .andExpect(status().isOk());
    }

    @Test
    void cannotMoveSomeoneElsesBooking() throws Exception {
        Booking booking = saved(student, workRoom, at(monday, 10), at(monday, 12), BookingStatus.CONFIRMED);

        mockMvc.perform(put("/api/bookings/{id}", booking.getId())
                        .header(HttpHeaders.AUTHORIZATION, tokenOf(otherStudent))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"start\": \"%sT14:00\", \"end\": \"%sT16:00\"}".formatted(monday, monday)))
                .andExpect(status().isForbidden());
    }

    @Test
    void cannotMoveABookingThatHasStarted() throws Exception {
        LocalDateTime start = LocalDateTime.now().minusMinutes(5);
        Booking booking = saved(student, workRoom, start, start.plusHours(1), BookingStatus.CONFIRMED);

        mockMvc.perform(put("/api/bookings/{id}", booking.getId())
                        .header(HttpHeaders.AUTHORIZATION, tokenOf(student))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"start\": \"%sT14:00\", \"end\": \"%sT16:00\"}".formatted(monday, monday)))
                .andExpect(status().isBadRequest());
    }

    // ---------------------------------------------------------------- SC-62 : présence et libération

    @Test
    void checkInIsAcceptedJustBeforeTheStart() throws Exception {
        LocalDateTime start = LocalDateTime.now().plusMinutes(5);
        Booking booking = saved(student, workRoom, start, start.plusHours(1), BookingStatus.CONFIRMED);

        mockMvc.perform(post("/api/bookings/{id}/check-in", booking.getId())
                        .header(HttpHeaders.AUTHORIZATION, tokenOf(student)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.checkedInAt", notNullValue()));
    }

    @Test
    void checkInIsRefusedOneHourBeforeTheStart() throws Exception {
        LocalDateTime start = LocalDateTime.now().plusHours(1);
        Booking booking = saved(student, workRoom, start, start.plusHours(1), BookingStatus.CONFIRMED);

        mockMvc.perform(post("/api/bookings/{id}/check-in", booking.getId())
                        .header(HttpHeaders.AUTHORIZATION, tokenOf(student)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void bookingWithoutCheckInIsReleasedAfter15MinutesAndTheRoomIsFreeAgain() {
        LocalDateTime start = LocalDateTime.now().minusMinutes(20);
        Booking noShow = saved(student, workRoom, start, start.plusHours(1), BookingStatus.CONFIRMED);
        Booking present = saved(otherStudent, tdRoom, start, start.plusHours(1), BookingStatus.CONFIRMED);
        present.setCheckedInAt(start.plusMinutes(2));
        bookingRepository.save(present);

        releaseService.releaseNoShows();

        assertThat(bookingRepository.findById(noShow.getId()).orElseThrow().getStatus()).isEqualTo(BookingStatus.RELEASED);
        assertThat(bookingRepository.findById(present.getId()).orElseThrow().getStatus()).isEqualTo(BookingStatus.CONFIRMED);
        assertThat(bookingRepository.existsOverlap(workRoom.getId(), LocalDateTime.now(), LocalDateTime.now().plusMinutes(30),
                BookingRepository.ACTIVE_STATUSES)).isFalse();
        assertThat(notificationRepository.countByUserIdAndReadFalse(student.getId())).isEqualTo(1);
    }

    // ---------------------------------------------------------------- SC-63 : export .ics

    @Test
    void calendarExportContainsOnlyUpcomingConfirmedBookings() throws Exception {
        saved(student, workRoom, at(monday, 10), at(monday, 12), BookingStatus.CONFIRMED);
        saved(student, workRoom, at(monday, 14), at(monday, 16), BookingStatus.CANCELLED);

        String ics = mockMvc.perform(get("/api/bookings/me.ics").header(HttpHeaders.AUTHORIZATION, tokenOf(student)))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/calendar"))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("attachment")))
                .andReturn().getResponse().getContentAsString();

        assertThat(ics).startsWith("BEGIN:VCALENDAR").contains("END:VCALENDAR");
        assertThat(ics.split("BEGIN:VEVENT", -1)).hasSize(2);   // une seule réservation exportée
        assertThat(ics).contains("LOCATION:Salle de travail V2\\, Bâtiment V2");
    }

    // ---------------------------------------------------------------- SC-40 : série hebdomadaire

    private String seriesBody(Room room, LocalDate first, LocalDate until) {
        return """
                {"roomId": %d, "firstDate": "%s", "untilDate": "%s", "startTime": "10:00", "endTime": "12:00"}
                """.formatted(room.getId(), first, until);
    }

    @Test
    void previewListsTheWeeksInConflict() throws Exception {
        saved(otherStudent, tdRoom, at(monday.plusWeeks(1), 10), at(monday.plusWeeks(1), 12), BookingStatus.CONFIRMED);

        mockMvc.perform(post("/api/bookings/recurring/preview")
                        .header(HttpHeaders.AUTHORIZATION, tokenOf(teacher))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(seriesBody(tdRoom, monday, monday.plusWeeks(3))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(4)))
                .andExpect(jsonPath("$[1].available").value(false))
                .andExpect(jsonPath("$[0].available").value(true));
    }

    @Test
    void seriesBooksTheFreeWeeksAndSkipsTheOthers() throws Exception {
        saved(otherStudent, tdRoom, at(monday.plusWeeks(1), 10), at(monday.plusWeeks(1), 12), BookingStatus.CONFIRMED);

        mockMvc.perform(post("/api/bookings/recurring")
                        .header(HttpHeaders.AUTHORIZATION, tokenOf(teacher))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(seriesBody(tdRoom, monday, monday.plusWeeks(3))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.created", hasSize(3)))
                .andExpect(jsonPath("$.skipped", hasSize(1)))
                .andExpect(jsonPath("$.skipped[0].date").value(monday.plusWeeks(1).toString()))
                .andExpect(jsonPath("$.seriesId", notNullValue()));
    }

    @Test
    void studentsCannotCreateASeries() throws Exception {
        mockMvc.perform(post("/api/bookings/recurring")
                        .header(HttpHeaders.AUTHORIZATION, tokenOf(student))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(seriesBody(workRoom, monday, monday.plusWeeks(3))))
                .andExpect(status().isForbidden());
    }

    @Test
    void seriesLongerThan20WeeksIsRejected() throws Exception {
        mockMvc.perform(post("/api/bookings/recurring")
                        .header(HttpHeaders.AUTHORIZATION, tokenOf(teacher))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(seriesBody(tdRoom, monday, monday.plusWeeks(25))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void wholeSeriesCanBeCancelled() throws Exception {
        String body = mockMvc.perform(post("/api/bookings/recurring")
                        .header(HttpHeaders.AUTHORIZATION, tokenOf(teacher))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(seriesBody(tdRoom, monday, monday.plusWeeks(2))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String seriesId = body.replaceAll(".*\"seriesId\":\"([^\"]+)\".*", "$1");

        mockMvc.perform(delete("/api/bookings/series/{seriesId}", seriesId)
                        .header(HttpHeaders.AUTHORIZATION, tokenOf(teacher)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cancelled").value(3));

        assertThat(bookingRepository.findBySeriesIdAndUserId(seriesId, teacher.getId()))
                .allMatch(b -> b.getStatus() == BookingStatus.CANCELLED);
    }
}
