package com.groupify.analytics.dto;

import java.util.List;

/** Contrat front : PromotionSummary (GET /api/analytics/promotions/{id}/summary). */
public record PromotionSummary(
        String promotionId,
        String label,
        int students,
        int courses,
        int groups,
        double avgGpaStdDev,
        double avgSkillCoverage,
        double activeRate,
        List<ClassSummary> classes) {

    public record ClassSummary(String className, int groups, double gpaStdDev, double activeRate) {}
}
