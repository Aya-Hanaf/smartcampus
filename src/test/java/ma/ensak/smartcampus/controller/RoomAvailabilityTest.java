package ma.ensak.smartcampus.controller;

import ma.ensak.smartcampus.config.JwtService;
import ma.ensak.smartcampus.model.Booking;
import ma.ensak.smartcampus.model.BookingStatus;
import ma.ensak.smartcampus.model.Building;
import ma.ensak.smartcampus.model.Equipment;
import ma.ensak.smartcampus.model.Role;
import ma.ensak.smartcampus.model.Room;
import ma.ensak.smartcampus.model.RoomType;
import ma.ensak.smartcampus.model.User;
import ma.ensak.smartcampus.repository.BookingRepository;
import ma.ensak.smartcampus.repository.BuildingRepository;
import ma.ensak.smartcampus.repository.EquipmentRepository;
import ma.ensak.smartcampus.repository.RoomRepository;
import ma.ensak.smartcampus.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class RoomAvailabilityTest {

    private static final String START = "2026-12-16T10:00";
    private static final String END = "2026-12-16T12:00";

    @Autowired private MockMvc mockMvc;
    @Autowired private BookingRepository bookingRepository;
    @Autowired private BuildingRepository buildingRepository;
    @Autowired private EquipmentRepository equipmentRepository;
    @Autowired private RoomRepository roomRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private JwtService jwtService;

    private User student;
    private Building building;

    @BeforeEach
    void setUp() {
        student = userRepository.save(new User("availability@ensak.ma", "unused", "Student", Role.STUDENT));
        building = buildingRepository.save(new Building("Bâtiment SC-14", "SC-14", "Campus"));
    }

    @Test
    void returnsFreeRoomsWithTheirDetailsAndRespectsAdjacentAndCancelledBookings() throws Exception {
        Room free = room("Salle libre");
        Room adjacent = room("Salle voisine d'un créneau");
        Room cancelled = room("Salle libérée");
        reserve(adjacent, LocalDateTime.parse(START).minusHours(1), LocalDateTime.parse(START), BookingStatus.CONFIRMED);
        reserve(cancelled, LocalDateTime.parse(START), LocalDateTime.parse(END), BookingStatus.CANCELLED);
        reserve(room("Salle confirmée"), LocalDateTime.parse(START), LocalDateTime.parse(END), BookingStatus.CONFIRMED);
        reserve(room("Salle en attente"), LocalDateTime.parse(START).plusHours(1), LocalDateTime.parse(END).plusHours(1), BookingStatus.PENDING);

        mockMvc.perform(withSlot(search()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].name", containsInAnyOrder(free.getName(), adjacent.getName(), cancelled.getName())))
                .andExpect(jsonPath("$[?(@.name == 'Salle libre')].capacity", containsInAnyOrder(12)))
                .andExpect(jsonPath("$[?(@.name == 'Salle libre')].buildingName", containsInAnyOrder(building.getName())));
    }

    @Test
    void returnsEmptyListWhenNoMatchingRoomIsFreeButKeepsCatalogSearchWithoutSlot() throws Exception {
        Room occupied = room("Salle occupée");
        reserve(occupied, LocalDateTime.parse(START), LocalDateTime.parse(END), BookingStatus.CONFIRMED);

        mockMvc.perform(withSlot(search())).andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
        mockMvc.perform(search()).andExpect(status().isOk()).andExpect(jsonPath("$[0].name").value(occupied.getName()));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            30 |                              | false | Projecteur seul;Ordinateur seul;Salle sans équipement;Salle occupée
               | Projecteur                   | false | Salle équipée;Projecteur seul;Salle occupée
               | Ordinateur portable          | false | Salle équipée;Ordinateur seul;Salle occupée
            20 | Projecteur,Ordinateur portable | true | Salle équipée
            21 | Projecteur,Ordinateur portable | true |
            """)
    void filtersRoomsByMinimumCapacityAndAllRequestedEquipment(
            String minCapacity, String equipment, boolean hasSlot, String expectedRooms) throws Exception {
        Equipment projector = equipmentRepository.save(new Equipment("Projecteur", "Projecteur HD"));
        Equipment computer = equipmentRepository.save(new Equipment("Ordinateur portable", "Portable"));
        room("Salle équipée", 20, projector, computer);
        room("Projecteur seul", 30, projector);
        room("Ordinateur seul", 35, computer);
        room("Salle sans équipement", 40);
        Room occupied = room("Salle occupée", 50, projector, computer);
        reserve(occupied, LocalDateTime.parse(START), LocalDateTime.parse(END), BookingStatus.CONFIRMED);

        User teacher = userRepository.save(new User("room-search@ensak.ma", "unused", "Teacher", Role.TEACHER));
        MockHttpServletRequestBuilder request = search(teacher);
        if (minCapacity != null) request.param("minCapacity", minCapacity);
        if (equipment != null) request.param("equipment", equipment);
        if (hasSlot) withSlot(request);

        mockMvc.perform(request)
                .andExpect(status().isOk())
                .andExpect(expectedRooms == null
                        ? jsonPath("$").isEmpty()
                        : jsonPath("$[*].name", containsInAnyOrder(expectedRooms.split(";"))));
    }

    @Test
    void rejectsMinimumCapacityBelowOne() throws Exception {
        mockMvc.perform(search().param("minCapacity", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").isNotEmpty());
    }

    @ParameterizedTest
    @CsvSource({
            "2026-12-16T10:00,",
            ",2026-12-16T12:00",
            "invalid,2026-12-16T12:00",
            "2026-12-16T10:00,2026-12-16T10:00",
            "2026-12-16T12:00,2026-12-16T10:00"
    })
    void rejectsInvalidSlots(String start, String end) throws Exception {
        MockHttpServletRequestBuilder request = search();
        if (start != null) request.param("start", start);
        if (end != null) request.param("end", end);

        mockMvc.perform(request).andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").isNotEmpty());
    }

    @Test
    void requiresAuthentication() throws Exception {
        mockMvc.perform(withSlot(get("/api/rooms"))).andExpect(status().isUnauthorized());
    }

    private Room room(String name) {
        return room(name, 12);
    }

    private Room room(String name, int capacity, Equipment... equipment) {
        Room room = new Room(name, capacity, RoomType.WORK, building);
        room.getEquipment().addAll(List.of(equipment));
        return roomRepository.save(room);
    }

    private void reserve(Room room, LocalDateTime start, LocalDateTime end, BookingStatus status) {
        bookingRepository.save(new Booking(student, room, start, end, status));
    }

    private MockHttpServletRequestBuilder search() {
        return search(student);
    }

    private MockHttpServletRequestBuilder search(User user) {
        return get("/api/rooms")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtService.generateToken(user))
                .param("building", building.getId().toString());
    }

    private MockHttpServletRequestBuilder withSlot(MockHttpServletRequestBuilder request) {
        return request.param("start", START).param("end", END);
    }
}
