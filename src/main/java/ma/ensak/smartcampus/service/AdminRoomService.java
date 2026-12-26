package ma.ensak.smartcampus.service;

import ma.ensak.smartcampus.dto.RoomResponseDto;
import ma.ensak.smartcampus.dto.RoomWriteRequest;
import ma.ensak.smartcampus.exception.InvalidRequestException;
import ma.ensak.smartcampus.exception.ResourceNotFoundException;
import ma.ensak.smartcampus.exception.RoomManagementConflictException;
import ma.ensak.smartcampus.model.Booking;
import ma.ensak.smartcampus.model.BookingStatus;
import ma.ensak.smartcampus.model.Building;
import ma.ensak.smartcampus.model.Equipment;
import ma.ensak.smartcampus.model.Room;
import ma.ensak.smartcampus.model.RoomMapper;
import ma.ensak.smartcampus.repository.BookingRepository;
import ma.ensak.smartcampus.repository.BuildingRepository;
import ma.ensak.smartcampus.repository.EquipmentRepository;
import ma.ensak.smartcampus.repository.RoomRepository;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;

import static ma.ensak.smartcampus.repository.BookingRepository.ACTIVE_STATUSES;

@Service
public class AdminRoomService {
    private final RoomRepository rooms;
    private final BuildingRepository buildings;
    private final EquipmentRepository equipment;
    private final BookingRepository bookings;
    private final AdminBookingNotificationService notifications;

    public AdminRoomService(RoomRepository rooms, BuildingRepository buildings,
                            EquipmentRepository equipment, BookingRepository bookings,
                            AdminBookingNotificationService notifications) {
        this.rooms = rooms;
        this.buildings = buildings;
        this.equipment = equipment;
        this.bookings = bookings;
        this.notifications = notifications;
    }

    @Transactional(readOnly = true)
    public List<RoomEntry> list() {
        return rooms.findAllByOrderByNameAscIdAsc().stream()
                .map(room -> new RoomEntry(RoomMapper.toDto(room), room.isActive()))
                .toList();
    }

    @Transactional(readOnly = true)
    public FormOptions options() {
        return new FormOptions(
                buildings.findAll().stream().map(b -> new Option(b.getId(), b.getName()))
                        .sorted(Comparator.comparing(Option::name)).toList(),
                equipment.findAll().stream().map(e -> new Option(e.getId(), e.getName()))
                        .sorted(Comparator.comparing(Option::name)).toList());
    }

    @Transactional
    public RoomResponseDto create(RoomWriteRequest input) {
        Building building = findBuilding(input.buildingId());
        return save(new Room(input.name().trim(), input.capacity(), input.type(), building), input);
    }

    @Transactional
    public RoomResponseDto update(Long id, RoomWriteRequest input) {
        Room room = lockRoom(id);
        room.setName(input.name().trim());
        room.setCapacity(input.capacity());
        room.setType(input.type());
        room.setBuilding(findBuilding(input.buildingId()));
        return save(room, input);
    }

    @Transactional(readOnly = true)
    public List<AffectedBooking> previewDeactivation(Long id) {
        Room room = rooms.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Salle introuvable."));
        return room.isActive()
                ? bookings.findFutureRoomBookings(id, LocalDateTime.now(), ACTIVE_STATUSES)
                          .stream().map(AffectedBooking::from).toList()
                : List.of();
    }

    @Transactional
    public List<AffectedBooking> deactivate(Long id, List<AffectedBooking> expected) {
        Room room = lockRoom(id);
        if (!room.isActive()) {
            return List.of();
        }

        List<Booking> locked = bookings.lockFutureRoomBookings(id, LocalDateTime.now(), ACTIVE_STATUSES);
        LocalDateTime now = LocalDateTime.now();
        List<Booking> affected = locked.stream()
                .filter(b -> b.getStartTime().isAfter(now) && ACTIVE_STATUSES.contains(b.getStatus()))
                .toList();
        List<AffectedBooking> actual = affected.stream().map(AffectedBooking::from).toList();
        if (!actual.equals(expected)) {
            throw new RoomManagementConflictException(
                    "Les réservations ont changé. Fermez et rouvrez la confirmation.");
        }

        room.deactivate();
        affected.forEach(b -> b.setStatus(BookingStatus.CANCELLED));
        for (Booking booking : affected) {
            notifications.notifyCancelledByAdmin(booking.getId(), "Salle désactivée : " + room.getName());
        }
        return actual;
    }

    private Room lockRoom(Long id) {
        return bookings.findRoomForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Salle introuvable."));
    }

    private Building findBuilding(Long id) {
        return buildings.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Bâtiment introuvable."));
    }

    private RoomResponseDto save(Room room, RoomWriteRequest input) {
        var equipmentIds = new HashSet<>(input.equipmentIds());
        List<Equipment> selected = equipment.findAllById(equipmentIds);
        if (selected.size() != equipmentIds.size()) {
            throw new InvalidRequestException("Un équipement sélectionné est introuvable.");
        }
        room.setFloor(input.floor());
        room.getEquipment().clear();
        room.getEquipment().addAll(selected);
        try {
            return RoomMapper.toDto(rooms.saveAndFlush(room));
        } catch (DataIntegrityViolationException ex) {
            if (ex.getCause() instanceof ConstraintViolationException violation
                    && violation.getConstraintName() != null
                    && violation.getConstraintName().toLowerCase(Locale.ROOT).contains("uk_room_building_name")) {
                throw new RoomManagementConflictException("Une salle porte déjà ce nom dans ce bâtiment.");
            }
            throw ex;
        }
    }

    public record RoomEntry(RoomResponseDto room, boolean active) {}
    public record Option(Long id, String name) {}
    public record FormOptions(List<Option> buildings, List<Option> equipment) {}
    public record AffectedBooking(Long id, LocalDateTime start, LocalDateTime end) {
        static AffectedBooking from(Booking booking) {
            return new AffectedBooking(booking.getId(), booking.getStartTime(), booking.getEndTime());
        }
    }
}
