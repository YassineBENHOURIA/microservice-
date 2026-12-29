package com.groupify.analytics.dto;

import com.groupify.analytics.domain.ReportScope;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record ReportRequest(@NotNull ReportScope scope, @NotBlank String scopeId, @NotBlank String period) {}
