package ma.ensak.smartcampus.dto;

import jakarta.validation.constraints.NotNull;

public record ChangeAccountStatusRequest(@NotNull Boolean active) {}
