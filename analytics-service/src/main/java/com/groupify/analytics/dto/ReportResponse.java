package com.groupify.analytics.dto;

import com.groupify.analytics.domain.ReportDoc;
import com.groupify.analytics.domain.ReportScope;
import com.groupify.analytics.domain.ReportStatus;
import java.time.Instant;

/** Contrat front : AnalyticsReport. */
public record ReportResponse(long id, ReportScope scope, String scopeId, String period, ReportStatus status, Instant generatedAt) {

    public static ReportResponse of(ReportDoc d) {
        return new ReportResponse(d.getId(), d.getScope(), d.getScopeId(), d.getPeriod(), d.getStatus(), d.getGeneratedAt());
    }
}
