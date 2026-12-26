package ma.ensak.smartcampus.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import ma.ensak.smartcampus.model.RoomType;

import java.util.List;

public record RoomWriteRequest(
        @NotBlank @Size(max = 100) String name,
        @NotNull @Positive Integer capacity,
        @NotNull RoomType type,
        Integer floor,
        @NotNull @Positive Long buildingId,
        @NotNull List<@NotNull @Positive Long> equipmentIds
) {}
