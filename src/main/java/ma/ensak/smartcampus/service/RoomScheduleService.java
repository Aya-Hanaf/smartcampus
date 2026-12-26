package ma.ensak.smartcampus.service;

import ma.ensak.smartcampus.dto.RoomScheduleResponse;
import ma.ensak.smartcampus.dto.RoomScheduleResponse.Day;
import ma.ensak.smartcampus.dto.RoomScheduleResponse.Slot;
import ma.ensak.smartcampus.exception.ResourceNotFoundException;
import ma.ensak.smartcampus.model.Booking;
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
import java.util.List;

import static ma.ensak.smartcampus.service.BookingService.CLOSING;
import static ma.ensak.smartcampus.service.BookingService.OPENING;

@Service
public class RoomScheduleService {
    private static final ZoneId CAMPUS_ZONE = ZoneId.of("Africa/Casablanca");

    private final RoomRepository roomRepository;
    private final BookingRepository bookingRepository;

    public RoomScheduleService(RoomRepository roomRepository, BookingRepository bookingRepository) {
        this.roomRepository = roomRepository;
        this.bookingRepository = bookingRepository;
    }

    @Transactional(readOnly = true)
    public RoomScheduleResponse getWeek(Long roomId, LocalDate date, boolean canSeeBookerNames) {
        if (!roomRepository.existsById(roomId)) {
            throw new ResourceNotFoundException("Salle introuvable.");
        }

        LocalDate selectedDate = date != null ? date : LocalDate.now(CAMPUS_ZONE);
        LocalDate weekStart = selectedDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate weekEnd = weekStart.plusDays(6);
        List<Booking> bookings = bookingRepository.findRoomBookingsOverlapping(
                roomId, weekStart.atTime(OPENING), weekEnd.atTime(CLOSING), BookingRepository.ACTIVE_STATUSES);

        List<Day> days = weekStart.datesUntil(weekEnd.plusDays(1))
                .map(day -> new Day(day, slotsForDay(day, bookings, canSeeBookerNames)))
                .toList();
        return new RoomScheduleResponse(weekStart, days);
    }

    private List<Slot> slotsForDay(LocalDate day, List<Booking> bookings, boolean canSeeBookerNames) {
        LocalDateTime opening = day.atTime(OPENING);
        LocalDateTime closing = day.atTime(CLOSING);
        LocalDateTime freeFrom = opening;
        List<Slot> slots = new ArrayList<>();

        for (Booking booking : bookings) {
            if (!booking.getStartTime().isBefore(closing)) {
                break;
            }
            if (!booking.getEndTime().isAfter(opening)) {
                continue;
            }
            LocalDateTime start = booking.getStartTime().isBefore(opening) ? opening : booking.getStartTime();
            LocalDateTime end = booking.getEndTime().isAfter(closing) ? closing : booking.getEndTime();
            if (start.isAfter(freeFrom)) {
                slots.add(new Slot(freeFrom.toLocalTime(), start.toLocalTime(), false, null));
            }
            String bookedBy = canSeeBookerNames ? booking.getUser().getFullName() : null;
            slots.add(new Slot(start.toLocalTime(), end.toLocalTime(), true, bookedBy));
            if (end.isAfter(freeFrom)) {
                freeFrom = end;
            }
        }
        if (freeFrom.isBefore(closing)) {
            slots.add(new Slot(freeFrom.toLocalTime(), CLOSING, false, null));
        }
        return slots;
    }
}
