package ma.ensak.smartcampus.service;

import ma.ensak.smartcampus.dto.RoomFilterParams;
import ma.ensak.smartcampus.dto.RoomResponseDto;
import ma.ensak.smartcampus.exception.ResourceNotFoundException;
import ma.ensak.smartcampus.model.Equipment;
import ma.ensak.smartcampus.model.Room;
import ma.ensak.smartcampus.model.RoomMapper;
import ma.ensak.smartcampus.model.RoomType;
import ma.ensak.smartcampus.repository.BookingRepository;
import ma.ensak.smartcampus.repository.RoomRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Service de gestion des salles.
 * Applique les filtres du catalogue et exclut les salles occupées sur le créneau demandé.
 */
@Service
public class RoomService {

    private final RoomRepository roomRepository;
    private final BookingRepository bookingRepository;
    private final ClosureAvailability closureAvailability;

    public RoomService(RoomRepository roomRepository, BookingRepository bookingRepository,
                       ClosureAvailability closureAvailability) {
        this.roomRepository = roomRepository;
        this.bookingRepository = bookingRepository;
        this.closureAvailability = closureAvailability;
    }

    @Transactional(readOnly = true)
    public RoomResponseDto findById(Long id) {
        return roomRepository.findById(id)
                .map(RoomMapper::toDto)
                .orElseThrow(() -> new ResourceNotFoundException("Salle introuvable."));
    }

    @Transactional(readOnly = true)
    public List<RoomResponseDto> findAllWithFilters(RoomFilterParams filter) {
        List<Room> rooms = roomRepository.findByActiveTrue();

        if (filter.start() != null) {
            var closed = closureAvailability.closedRooms(filter.start(), filter.end());
            if (closed.campusClosed()) return List.of();
            Set<Long> bookedRoomIds = new HashSet<>(bookingRepository.findBookedRoomIds(
                    filter.start(), filter.end(), BookingRepository.ACTIVE_STATUSES));
            rooms = rooms.stream()
                    .filter(room -> !closed.contains(room.getId()))
                    .filter(room -> !bookedRoomIds.contains(room.getId()))
                    .toList();
        }

        if (filter.capacity() != null) {
            int capacity = filter.capacity();
            rooms = rooms.stream()
                    .filter(r -> r.getCapacity() == capacity)
                    .collect(Collectors.toList());
        }

        if (filter.minCapacity() != null) {
            int minCapacity = filter.minCapacity();
            rooms = rooms.stream()
                    .filter(room -> room.getCapacity() >= minCapacity)
                    .toList();
        }

        if (filter.type() != null) {
            RoomType type = filter.type();
            rooms = rooms.stream()
                    .filter(r -> r.getType() == type)
                    .collect(Collectors.toList());
        }

        if (filter.buildingId() != null) {
            Long buildingId = filter.buildingId();
            rooms = rooms.stream()
                    .filter(r -> r.getBuilding().getId().equals(buildingId))
                    .collect(Collectors.toList());
        }

        List<String> equipmentNames = filter.equipment();
        if (equipmentNames != null && !equipmentNames.isEmpty()) {
            Set<String> requestedEquipment = new HashSet<>(equipmentNames);
            rooms = rooms.stream()
                    .filter(room -> {
                        Set<String> roomEquipment = room.getEquipment().stream()
                                .map(Equipment::getName)
                                .collect(Collectors.toSet());
                        return requestedEquipment.stream()
                                .allMatch(roomEquipment::contains);
                    })
                    .collect(Collectors.toList());
        }

        // Filtre: mot-clé (recherche dans le nom)
        if (filter.keyword() != null && !filter.keyword().isBlank()) {
            String keyword = filter.keyword().toLowerCase();
            rooms = rooms.stream()
                    .filter(r -> r.getName().toLowerCase().contains(keyword))
                    .collect(Collectors.toList());
        }

        // Conversion DTO
        return RoomMapper.toDtoList(rooms);
    }
}
