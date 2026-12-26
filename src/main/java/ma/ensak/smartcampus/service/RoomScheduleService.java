package ma.ensak.smartcampus.service;

import ma.ensak.smartcampus.dto.RoomScheduleResponse;
import ma.ensak.smartcampus.dto.RoomScheduleResponse.Day;
import ma.ensak.smartcampus.dto.RoomScheduleResponse.Slot;
import ma.ensak.smartcampus.exception.ResourceNotFoundException;
import ma.ensak.smartcampus.repository.BookingRepository;
import ma.ensak.smartcampus.repository.RoomRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static ma.ensak.smartcampus.service.BookingService.CLOSING;
import static ma.ensak.smartcampus.service.BookingService.OPENING;

@Service
public class RoomScheduleService {
    private static final ZoneId CAMPUS_ZONE = ZoneId.of("Africa/Casablanca");

    private final RoomRepository roomRepository;
    private final BookingRepository bookingRepository;
    private final ClosureAvailability closureAvailability;

    public RoomScheduleService(RoomRepository roomRepository, BookingRepository bookingRepository,
                               ClosureAvailability closureAvailability) {
        this.roomRepository = roomRepository;
        this.bookingRepository = bookingRepository;
        this.closureAvailability = closureAvailability;
    }

    @Transactional(readOnly = true)
    public RoomScheduleResponse getWeek(Long roomId, LocalDate date, boolean canSeeBookerNames) {
        if (!roomRepository.existsById(roomId)) {
            throw new ResourceNotFoundException("Salle introuvable.");
        }

        LocalDate selectedDate = date != null ? date : LocalDate.now(CAMPUS_ZONE);
        LocalDate weekStart = selectedDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate weekEnd = weekStart.plusDays(6);
        var periods = new ArrayList<BusyPeriod>();
        bookingRepository.findRoomBookingsOverlapping(
                roomId, weekStart.atTime(OPENING), weekEnd.atTime(CLOSING), BookingRepository.ACTIVE_STATUSES)
                .forEach(booking -> periods.add(new BusyPeriod(booking.getStartTime(), booking.getEndTime(),
                        canSeeBookerNames ? booking.getUser().getFullName() : null)));
        closureAvailability.forRoom(roomId, weekStart.atTime(OPENING), weekEnd.atTime(CLOSING))
                .forEach(closure -> periods.add(new BusyPeriod(closure.getStart(), closure.getEnd(), null)));
        periods.sort(Comparator.comparing(BusyPeriod::start));

        List<Day> days = weekStart.datesUntil(weekEnd.plusDays(1))
                .map(day -> new Day(day, slotsForDay(day, periods)))
                .toList();
        return new RoomScheduleResponse(weekStart, days);
    }

    private List<Slot> slotsForDay(LocalDate day, List<BusyPeriod> periods) {
        LocalDateTime opening = day.atTime(OPENING);
        LocalDateTime closing = day.atTime(CLOSING);
        LocalDateTime freeFrom = opening;
        List<Slot> slots = new ArrayList<>();

        for (BusyPeriod period : periods) {
            if (!period.start().isBefore(closing)) {
                break;
            }
            if (!period.end().isAfter(freeFrom)) {
                continue;
            }
            LocalDateTime start = period.start().isBefore(freeFrom) ? freeFrom : period.start();
            LocalDateTime end = period.end().isAfter(closing) ? closing : period.end();
            if (start.isAfter(freeFrom)) {
                slots.add(new Slot(freeFrom.toLocalTime(), start.toLocalTime(), false, null));
            }
            slots.add(new Slot(start.toLocalTime(), end.toLocalTime(), true, period.bookedBy()));
            if (end.isAfter(freeFrom)) {
                freeFrom = end;
            }
        }
        if (freeFrom.isBefore(closing)) {
            slots.add(new Slot(freeFrom.toLocalTime(), CLOSING, false, null));
        }
        return slots;
    }

    private record BusyPeriod(LocalDateTime start, LocalDateTime end, String bookedBy) {}
}
