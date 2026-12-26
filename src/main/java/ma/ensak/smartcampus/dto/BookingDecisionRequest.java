package ma.ensak.smartcampus.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;

public record BookingDecisionRequest(
        @NotNull Decision decision,
        @NotNull LocalDateTime expectedStart,
        @NotNull LocalDateTime expectedEnd,
        @Size(max = 500) String reason
) {
    public enum Decision { APPROVE, REFUSE }
}
