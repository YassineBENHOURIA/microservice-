package com.groupify.analytics.dto;

import java.time.Instant;
import java.util.List;

/** Contrat front : BalanceReport (GET /api/analytics/courses/{id}/balance). */
public record BalanceReport(
        long courseId,
        long projectId,
        double gpaStdDev,
        double skillCoverage,
        double diversityIndex,
        double randomBaselineGpaStdDev,
        List<GroupBalance> groups,
        Instant computedAt) {

    public record GroupBalance(long groupId, String name, double avgGpa, double skillCoverage, double diversityIndex) {}
}
