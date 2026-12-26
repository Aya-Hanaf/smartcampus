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
import ma.ensak.smartcampus.repository.RoomRepository;
import ma.ensak.smartcampus.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class RoomScheduleTest {
    private static final String ENDPOINT = "/api/rooms/{id}/schedule";

    @Autowired private MockMvc mockMvc;
    @Autowired private BookingRepository bookingRepository;
    @Autowired private BuildingRepository buildingRepository;
    @Autowired private RoomRepository roomRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private JwtService jwtService;

    private Room room;
    private User teacher;

    @BeforeEach
    void setUp() {
        Building building = buildingRepository.save(new Building("Bâtiment SC-36", "SC-36", "Campus"));
        room = roomRepository.save(new Room("Salle planning", 20, RoomType.WORK, building));
        teacher = user(Role.TEACHER);
    }

    @Test
    void showsSevenDaysWithExactFreeAndOccupiedIntervalsDuringCampusHours() throws Exception {
        book(room, "2027-01-04T07:30", "2027-01-04T09:15", BookingStatus.CONFIRMED);
        book(room, "2027-01-04T09:15", "2027-01-04T10:30", BookingStatus.PENDING);
        book(room, "2027-01-04T12:00", "2027-01-04T13:00", BookingStatus.CANCELLED);
        book(room, "2027-01-04T18:30", "2027-01-04T20:00", BookingStatus.CONFIRMED);
        book(room, "2027-01-04T20:00", "2027-01-04T21:00", BookingStatus.CONFIRMED);
        Room otherRoom = roomRepository.save(new Room("Autre salle", 20, RoomType.WORK, room.getBuilding()));
        book(otherRoom, "2027-01-05T09:00", "2027-01-05T10:00", BookingStatus.CONFIRMED);

        mockMvc.perform(schedule(teacher, "2027-01-06"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.weekStart").value("2027-01-04"))
                .andExpect(jsonPath("$.days.length()").value(7))
                .andExpect(jsonPath("$.days[6].date").value("2027-01-10"))
                .andExpect(jsonPath("$.days[0].slots[*].start", contains("08:00:00", "09:15:00", "10:30:00", "18:30:00")))
                .andExpect(jsonPath("$.days[0].slots[*].end", contains("09:15:00", "10:30:00", "18:30:00", "19:00:00")))
                .andExpect(jsonPath("$.days[0].slots[*].occupied", contains(true, true, false, true)))
                .andExpect(jsonPath("$.days[1].slots[*].occupied", contains(false)))
                .andExpect(jsonPath("$.days[6].slots[0].start").value("08:00:00"))
                .andExpect(jsonPath("$.days[6].slots[0].end").value("19:00:00"));
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"TEACHER", "STUDENT"})
    void omitsBookerNamesForNonAdminsEvenOnTheirOwnBooking(Role role) throws Exception {
        book(room, "2027-01-04T08:00", "2027-01-04T09:00", BookingStatus.CONFIRMED);

        mockMvc.perform(schedule(role == Role.TEACHER ? teacher : user(role), "2027-01-04"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.days[0].slots[0].occupied").value(true))
                .andExpect(jsonPath("$..bookedBy").isEmpty());
    }

    @Test
    void adminSeesBookerNamesAndCanSelectAdjacentWeeksAcrossYears() throws Exception {
        book(room, "2026-12-28T08:00", "2026-12-28T09:00", BookingStatus.CONFIRMED);
        User admin = user(Role.ADMIN);

        mockMvc.perform(schedule(admin, "2026-12-28"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.days[0].slots[0].bookedBy").value(teacher.getFullName()))
                .andExpect(jsonPath("$.days[0].slots[1].bookedBy").doesNotExist());
        mockMvc.perform(schedule(admin, "2027-01-04"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.weekStart").value("2027-01-04"))
                .andExpect(jsonPath("$.days[*].slots[?(@.occupied == true)]").isEmpty());
    }

    @Test
    void rejectsInvalidDateMissingRoomAndUnauthenticatedRequests() throws Exception {
        mockMvc.perform(schedule(teacher, "not-a-date")).andExpect(status().isBadRequest());
        mockMvc.perform(get(ENDPOINT, Long.MAX_VALUE).header(HttpHeaders.AUTHORIZATION, authorization(teacher)))
                .andExpect(status().isNotFound());
        mockMvc.perform(get(ENDPOINT, room.getId())).andExpect(status().isUnauthorized());
    }

    private User user(Role role) {
        return userRepository.save(new User(role.name() + "-schedule@ensak.ma", "unused", role.name() + " Planning", role));
    }

    private void book(Room bookedRoom, String start, String end, BookingStatus status) {
        bookingRepository.save(new Booking(teacher, bookedRoom, LocalDateTime.parse(start), LocalDateTime.parse(end), status));
    }

    private MockHttpServletRequestBuilder schedule(User viewer, String weekStart) {
        return get(ENDPOINT, room.getId())
                .header(HttpHeaders.AUTHORIZATION, authorization(viewer))
                .param("weekStart", weekStart);
    }

    private String authorization(User viewer) {
        return "Bearer " + jwtService.generateToken(viewer);
    }
}
