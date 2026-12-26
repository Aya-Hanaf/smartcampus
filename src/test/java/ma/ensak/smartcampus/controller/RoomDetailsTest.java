package ma.ensak.smartcampus.controller;

import jakarta.persistence.EntityManager;
import ma.ensak.smartcampus.config.JwtService;
import ma.ensak.smartcampus.model.Building;
import ma.ensak.smartcampus.model.Equipment;
import ma.ensak.smartcampus.model.Role;
import ma.ensak.smartcampus.model.Room;
import ma.ensak.smartcampus.model.RoomType;
import ma.ensak.smartcampus.model.User;
import ma.ensak.smartcampus.repository.BuildingRepository;
import ma.ensak.smartcampus.repository.EquipmentRepository;
import ma.ensak.smartcampus.repository.RoomRepository;
import ma.ensak.smartcampus.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class RoomDetailsTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtService jwtService;
    @Autowired private UserRepository userRepository;
    @Autowired private RoomRepository roomRepository;
    @Autowired private BuildingRepository buildingRepository;
    @Autowired private EquipmentRepository equipmentRepository;
    @Autowired private EntityManager entityManager;

    private String authorization;

    @BeforeEach
    void setUp() {
        User student = userRepository.save(new User("room-details@ensak.ma", "unused", "Student", Role.STUDENT));
        authorization = "Bearer " + jwtService.generateToken(student);
    }

    @Test
    void returnsPersistedRoomDetails() throws Exception {
        Building building = buildingRepository.save(new Building("Bâtiment des sciences", "DETAILS", "Campus"));
        Room room = new Room("Laboratoire de physique", 24, RoomType.LABORATORY, building);
        room.setFloor(2);
        room.getEquipment().add(equipmentRepository.save(new Equipment("Oscilloscope", "Numérique")));
        room.getEquipment().add(equipmentRepository.save(new Equipment("Générateur", "Basse fréquence")));
        Long roomId = roomRepository.saveAndFlush(room).getId();
        entityManager.clear();

        mockMvc.perform(get("/api/rooms/{id}", roomId).header(HttpHeaders.AUTHORIZATION, authorization))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(roomId))
                .andExpect(jsonPath("$.name").value("Laboratoire de physique"))
                .andExpect(jsonPath("$.buildingName").value("Bâtiment des sciences"))
                .andExpect(jsonPath("$.floor").value(2))
                .andExpect(jsonPath("$.capacity").value(24))
                .andExpect(jsonPath("$.type").value("LABORATORY"))
                .andExpect(jsonPath("$.equipment[*].name", containsInAnyOrder("Oscilloscope", "Générateur")));
    }

    @Test
    void returnsClearNotFoundErrorForUnknownRoom() throws Exception {
        mockMvc.perform(get("/api/rooms/{id}", Long.MAX_VALUE).header(HttpHeaders.AUTHORIZATION, authorization))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Salle introuvable."));
    }
}
