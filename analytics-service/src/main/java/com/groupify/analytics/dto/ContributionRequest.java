package com.groupify.analytics.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.time.Instant;
import java.util.Map;

public record ContributionRequest(
        @NotBlank String eventId,
        @NotBlank String studentId,
        @NotNull Long groupId,
        @NotNull Long courseId,
        @NotBlank String type,
        @PositiveOrZero Double weight,
        Map<String, Object> metadata,
        Instant occurredAt) {}
