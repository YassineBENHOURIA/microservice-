package com.groupify.analytics.messaging;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Contrats des événements consommés (JSON sur l'exchange "groupify.events").
 * PROPOSITION à valider avec les responsables des autres services : noms de champs et clés de routage.
 */
public final class Events {
    private Events() {}

    /** Clé de routage : profile.updated (User / Profiling, après import ou mise à jour d'un profil). */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record StudentProfileUpdated(String studentId, String displayName, Double gpa, Map<String, Integer> skills,
                                        Integer clusterId, String classId, String promotion) {}

    /** Clé de routage : group.formed (Course / Group, à la publication des groupes). */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record GroupFormed(Long groupId, Long courseId, String courseCode, Long projectId, String name,
                              List<String> memberIds, String status) {}

    /** Clés de routage : contribution.recorded et deliverable.submitted (type = COMMIT, DOCUMENT, MEETING, REVIEW, DELIVERABLE_SUBMITTED...). */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ContributionRecorded(String eventId, String studentId, Long groupId, Long courseId, String type,
                                       Double weight, Map<String, Object> metadata, Instant occurredAt) {}

    /** Clé de routage : badge.awarded (Gamification). */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record BadgeAwarded(String eventId, String studentId, Long groupId, String badgeCode, Instant awardedAt) {}
}
