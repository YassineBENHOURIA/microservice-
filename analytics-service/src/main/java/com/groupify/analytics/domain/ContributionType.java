package com.groupify.analytics.domain;

/** Types de contribution (alignés sur le front : COMMIT, DOCUMENT, MEETING, REVIEW) + tâche et livrable. */
public enum ContributionType {
    COMMIT(1.0), DOCUMENT(2.0), MEETING(1.0), REVIEW(2.0), TASK_COMPLETED(3.0), DELIVERABLE_SUBMITTED(5.0);

    private final double defaultWeight;

    ContributionType(double defaultWeight) { this.defaultWeight = defaultWeight; }

    public double defaultWeight() { return defaultWeight; }
}
