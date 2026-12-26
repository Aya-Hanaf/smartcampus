package ma.ensak.smartcampus.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public record RoomScheduleResponse(LocalDate weekStart, List<Day> days) {
    public record Day(LocalDate date, List<Slot> slots) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Slot(LocalTime start, LocalTime end, boolean occupied, String bookedBy) {}
}
