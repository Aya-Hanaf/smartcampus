package ma.ensak.smartcampus.service;

import ma.ensak.smartcampus.model.Room;
import ma.ensak.smartcampus.repository.BookingRepository;
import ma.ensak.smartcampus.repository.RoomRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * SC-47 : cherche des salles libres équivalentes à une salle donnée, sur le même créneau.
 * Équivalente = même type et capacité au moins égale. Libre = aucune réservation PENDING ou CONFIRMED
 * qui chevauche le créneau (même règle que SC-37). Le même bâtiment est proposé en premier,
 * puis la capacité la plus proche.
 */
@Service
public class AlternativeRoomFinder {

    private final RoomRepository roomRepository;
    private final BookingRepository bookingRepository;
    private final ClosureAvailability closureAvailability;

    public AlternativeRoomFinder(RoomRepository roomRepository, BookingRepository bookingRepository,
                                 ClosureAvailability closureAvailability) {
        this.roomRepository = roomRepository;
        this.bookingRepository = bookingRepository;
        this.closureAvailability = closureAvailability;
    }

    @Transactional(readOnly = true)
    public List<AlternativeRoom> findAlternatives(Room original, LocalDateTime start, LocalDateTime end, int limit) {
        var closed = closureAvailability.closedRooms(start, end);
        if (closed.campusClosed()) return List.of();
        Set<Long> busyRoomIds = new HashSet<>(
                bookingRepository.findBookedRoomIds(start, end, BookingRepository.ACTIVE_STATUSES));
        Long originalBuildingId = original.getBuilding().getId();

        return roomRepository.findByTypeAndActiveTrue(original.getType()).stream()
                .filter(room -> !closed.contains(room.getId()))
                .filter(room -> !room.getId().equals(original.getId()))
                .filter(room -> room.getCapacity() >= original.getCapacity())
                .filter(room -> !busyRoomIds.contains(room.getId()))
                .sorted(Comparator
                        .comparing((Room room) -> !room.getBuilding().getId().equals(originalBuildingId))
                        .thenComparingInt(Room::getCapacity)
                        .thenComparing(Room::getName))
                .limit(limit)
                .map(room -> new AlternativeRoom(room.getId(), room.getName(),
                        room.getBuilding().getName(), room.getCapacity()))
                .toList();
    }
}
