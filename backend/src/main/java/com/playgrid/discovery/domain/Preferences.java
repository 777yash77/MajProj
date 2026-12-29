package com.playgrid.discovery.domain;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

public record Preferences(
        @NotBlank @Size(max=80) String firstName, @NotBlank @Size(max=80) String displayName,
        @NotNull Gender gender, @NotNull LocalDate birthDate, @NotNull UUID districtId,
        @Size(max=120) String playArea, @Min(1) @Max(200) int radiusKm,
        @Min(1) @Max(3) int step, boolean completed, int revision,
        @NotNull @Size(max=6) List<@NotNull @Valid Sport> sports) {
    public enum Gender { MALE, FEMALE, OTHER, PRIVATE }
    public enum Opponent { MALE, FEMALE, ANY }
    public enum Experience { BEGINNER, INTERMEDIATE, ADVANCED, COMPETITIVE }
    public enum Intent { FRIENDLY, COMPETITIVE }
    public enum Goal { HAVE, NEED, CREATE, CASUAL, OPPONENT, PARTNER, COURT, FRIENDS }
    public enum Mode { SINGLES, DOUBLES }
    public record Sport(@NotBlank String code, Experience experience, @Size(max=80) String position,
                        Intent intent, @Size(max=7) List<@Min(1) @Max(7) Integer> days,
                        LocalTime start, LocalTime end, Goal goal, Mode mode,
                        @Min(1) @Max(200) Integer radiusKm, @Min(0) @Max(100000000) Long budgetPaise,
                        Opponent opponentGender, boolean discoverable) {}
}