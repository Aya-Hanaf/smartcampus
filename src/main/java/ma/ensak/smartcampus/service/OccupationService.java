package ma.ensak.smartcampus.service;

import ma.ensak.smartcampus.exception.InvalidRequestException;
import ma.ensak.smartcampus.model.BookingStatus;
import ma.ensak.smartcampus.repository.BookingRepository;
import ma.ensak.smartcampus.repository.BookingRepository.OccupationBooking;
import ma.ensak.smartcampus.repository.RoomRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static ma.ensak.smartcampus.service.BookingService.CLOSING;
import static ma.ensak.smartcampus.service.BookingService.OPENING;

@Service
public class OccupationService {
    private final RoomRepository rooms;
    private final BookingRepository bookings;

    public OccupationService(RoomRepository rooms, BookingRepository bookings) {
        this.rooms = rooms;
        this.bookings = bookings;
    }

    @Transactional(readOnly = true)
    public Report report(LocalDate from, LocalDate to) {
        long days = ChronoUnit.DAYS.between(from, to) + 1;
        if (days < 1 || days > 366 || from.getYear() < 1 || to.getYear() > 9999) {
            throw new InvalidRequestException("Choisissez une période valide de 366 jours maximum.");
        }

        LocalDate endExclusive = to.plusDays(1);
        long nominalMinutes = from.datesUntil(endExclusive)
                .filter(day -> day.getDayOfWeek() != DayOfWeek.SUNDAY)
                .count() * Duration.between(OPENING, CLOSING).toMinutes();

        var catalogue = rooms.findOccupationRooms();
        Map<Long, Totals> roomTotals = new HashMap<>();
        LocalDateTime start = from.atStartOfDay();
        LocalDateTime end = endExclusive.atStartOfDay();

        for (OccupationBooking booking : bookings.findOccupationBookings(start, end)) {
            Totals totals = roomTotals.computeIfAbsent(booking.getRoomId(), id -> new Totals());
            if (booking.getStatus() == BookingStatus.CONFIRMED) {
                totals.bookedSeconds += bookedSeconds(booking, from, to);
            }
            if (!booking.getStartTime().isBefore(start)) {
                totals.requests++;
                if (booking.getStatus() == BookingStatus.RELEASED) {
                    totals.noShows++;
                }
            }
        }

        List<RoomRate> roomRates = new ArrayList<>();
        Map<Long, BuildingTotals> buildingTotals = new LinkedHashMap<>();
        long noShows = 0;
        for (var room : catalogue) {
            Totals totals = roomTotals.getOrDefault(room.getRoomId(), new Totals());
            roomRates.add(new RoomRate(room.getRoomId(), room.getRoomName(), room.getBuildingName(),
                    room.getActive(), rate(totals.bookedSeconds, nominalMinutes), totals.requests, totals.noShows));
            BuildingTotals building = buildingTotals.computeIfAbsent(room.getBuildingId(),
                    id -> new BuildingTotals(id, room.getBuildingName()));
            building.bookedSeconds += totals.bookedSeconds;
            building.nominalMinutes += nominalMinutes;
            noShows += totals.noShows;
        }

        List<BuildingRate> buildingRates = buildingTotals.values().stream()
                .map(b -> new BuildingRate(b.id, b.name, rate(b.bookedSeconds, b.nominalMinutes)))
                .toList();
        List<RoomRate> topRooms = roomRates.stream()
                .filter(room -> room.requests() > 0)
                .sorted(Comparator.comparingLong(RoomRate::requests).reversed().thenComparing(RoomRate::roomId))
                .limit(5)
                .toList();
        return new Report(from, to, roomRates, buildingRates, topRooms, noShows);
    }

    private static long bookedSeconds(OccupationBooking booking, LocalDate from, LocalDate to) {
        LocalDate firstDay = booking.getStartTime().toLocalDate();
        LocalDate lastDay = booking.getEndTime().toLocalDate();
        LocalDate first = firstDay.isBefore(from) ? from : firstDay;
        LocalDate last = lastDay.isAfter(to) ? to : lastDay;
        long seconds = 0;

        for (LocalDate day = first; !day.isAfter(last); day = day.plusDays(1)) {
            if (day.getDayOfWeek() == DayOfWeek.SUNDAY) continue;
            LocalDateTime opens = day.atTime(OPENING);
            LocalDateTime closes = day.atTime(CLOSING);
            LocalDateTime start = booking.getStartTime().isAfter(opens) ? booking.getStartTime() : opens;
            LocalDateTime end = booking.getEndTime().isBefore(closes) ? booking.getEndTime() : closes;
            if (end.isAfter(start)) {
                seconds += Duration.between(start, end).toSeconds();
            }
        }
        return seconds;
    }

    private static Rate rate(long bookedSeconds, long nominalMinutes) {
        Double percent = nominalMinutes == 0 ? null
                : Math.round(10_000.0 * bookedSeconds / (nominalMinutes * 60.0)) / 100.0;
        return new Rate(bookedSeconds / 60.0, nominalMinutes, percent);
    }

    private static final class Totals {
        long bookedSeconds;
        long requests;
        long noShows;
    }

    private static final class BuildingTotals {
        final Long id;
        final String name;
        long bookedSeconds;
        long nominalMinutes;

        BuildingTotals(Long id, String name) {
            this.id = id;
            this.name = name;
        }
    }

    public record Rate(double bookedMinutes, long nominalMinutes, Double percent) {}
    public record RoomRate(Long roomId, String roomName, String buildingName, boolean active,
                           Rate rate, long requests, long noShows) {}
    public record BuildingRate(Long buildingId, String buildingName, Rate rate) {}
    public record Report(LocalDate from, LocalDate to, List<RoomRate> rooms,
                         List<BuildingRate> buildings, List<RoomRate> topRooms, long noShows) {}
}
