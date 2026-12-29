package com.groupify.analytics.dto;

import java.util.List;

/** Contrat front : CourseEngagement (GET /api/analytics/courses/{id}/engagement). */
public record CourseEngagement(
        long courseId,
        List<TeamEngagement> teams,
        double activeRate,
        int contributionsLast7Days,
        double deliverablesOnTimeRate) {

    public record TeamEngagement(long teamId, String name, int points, int badges, double activeRate, List<Integer> weekly) {}
}
