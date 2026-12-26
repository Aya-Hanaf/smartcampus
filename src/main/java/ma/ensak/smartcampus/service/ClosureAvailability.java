package ma.ensak.smartcampus.service;

import ma.ensak.smartcampus.exception.InvalidBookingException;
import ma.ensak.smartcampus.model.Closure;
import ma.ensak.smartcampus.repository.ClosureRepository;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Component
public class ClosureAvailability {
    private final ClosureRepository closures;

    public ClosureAvailability(ClosureRepository closures) {
        this.closures = closures;
    }

    public boolean blocks(Long roomId, LocalDateTime start, LocalDateTime end) {
        return closures.blocks(roomId, start, end);
    }

    public void requireOpen(Long roomId, LocalDateTime start, LocalDateTime end) {
        if (blocks(roomId, start, end)) {
            throw new InvalidBookingException("La salle est fermée sur ce créneau.");
        }
    }

    public List<Closure> forRoom(Long roomId, LocalDateTime start, LocalDateTime end) {
        return closures.findOverlapping(start, end).stream()
                .filter(c -> c.getRoom() == null || roomId.equals(c.getRoom().getId()))
                .toList();
    }

    public ClosedRooms closedRooms(LocalDateTime start, LocalDateTime end) {
        List<Closure> overlapping = closures.findOverlapping(start, end);
        return new ClosedRooms(overlapping.stream().anyMatch(c -> c.getRoom() == null),
                overlapping.stream().filter(c -> c.getRoom() != null)
                        .map(c -> c.getRoom().getId()).collect(Collectors.toSet()));
    }

    public record ClosedRooms(boolean campusClosed, Set<Long> roomIds) {
        public boolean contains(Long roomId) {
            return campusClosed || roomIds.contains(roomId);
        }
    }
}
