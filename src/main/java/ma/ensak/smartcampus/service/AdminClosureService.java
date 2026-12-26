package ma.ensak.smartcampus.service;

import ma.ensak.smartcampus.exception.InvalidRequestException;
import ma.ensak.smartcampus.exception.ResourceNotFoundException;
import ma.ensak.smartcampus.model.BookingStatus;
import ma.ensak.smartcampus.model.Closure;
import ma.ensak.smartcampus.repository.BookingRepository;
import ma.ensak.smartcampus.repository.ClosureRepository;
import ma.ensak.smartcampus.repository.RoomRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class AdminClosureService {
    private final ClosureRepository closures;
    private final RoomRepository rooms;
    private final BookingRepository bookings;
    private final ClosureLock lock;
    private final AdminBookingNotificationService notifications;

    public AdminClosureService(ClosureRepository closures, RoomRepository rooms,
                               BookingRepository bookings, ClosureLock lock,
                               AdminBookingNotificationService notifications) {
        this.closures = closures;
        this.rooms = rooms;
        this.bookings = bookings;
        this.lock = lock;
        this.notifications = notifications;
    }

    @Transactional(readOnly = true)
    public List<Entry> list() {
        return closures.findForAdmin().stream().map(Entry::from).toList();
    }

    @Transactional
    public Created create(Long roomId, LocalDateTime start, LocalDateTime end, String reason) {
        if (!end.isAfter(start)) {
            throw new InvalidRequestException("La fin doit être après le début de la fermeture.");
        }
        lock.forClosure();
        var room = roomId == null ? null : rooms.findById(roomId)
                .orElseThrow(() -> new ResourceNotFoundException("Salle introuvable."));
        var closure = closures.save(new Closure(room, start, end, reason.trim()));

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime cutoff = start.isAfter(now) ? start : now;
        if (!end.isAfter(cutoff)) {
            return new Created(Entry.from(closure), List.of());
        }

        var affected = bookings.lockBookingsForClosure(roomId, cutoff, end, BookingRepository.ACTIVE_STATUSES);
        LocalDateTime afterLock = LocalDateTime.now();
        var cancelled = affected.stream()
                .filter(booking -> booking.getEndTime().isAfter(afterLock))
                .filter(booking -> BookingRepository.ACTIVE_STATUSES.contains(booking.getStatus()))
                .toList();
        cancelled.forEach(booking -> booking.setStatus(BookingStatus.CANCELLED));
        cancelled.forEach(booking -> notifications.notifyCancelledByAdmin(booking.getId(), closure.getReason()));
        return new Created(Entry.from(closure), cancelled.stream().map(booking -> booking.getId()).toList());
    }

    @Transactional
    public void delete(Long id) {
        lock.forClosure();
        var closure = closures.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Fermeture introuvable."));
        closures.delete(closure);
    }

    public record Entry(Long id, Long roomId, LocalDateTime start, LocalDateTime end, String reason) {
        static Entry from(Closure closure) {
            var room = closure.getRoom();
            return new Entry(closure.getId(), room == null ? null : room.getId(),
                    closure.getStart(), closure.getEnd(), closure.getReason());
        }
    }

    public record Created(Entry closure, List<Long> cancelledBookingIds) {}
}
