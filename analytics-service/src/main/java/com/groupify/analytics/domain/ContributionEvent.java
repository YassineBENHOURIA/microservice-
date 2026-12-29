package com.groupify.analytics.domain;

import java.time.Instant;
import java.util.Map;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

/** Événement de contribution : append-only. eventId unique => idempotence. */
@Document("contribution_events")
@CompoundIndex(name = "group_time", def = "{\"groupId\": 1, \"occurredAt\": -1}")
public record ContributionEvent(
        @Id String id,
        @Indexed(unique = true) String eventId,
        String studentId,
        Long groupId,
        Long courseId,
        ContributionType type,
        double weight,
        Map<String, Object> metadata,
        Instant occurredAt) {

    public ContributionEvent {
        if (metadata == null) metadata = Map.of();
    }

    public boolean isDeliverable() { return type == ContributionType.DELIVERABLE_SUBMITTED; }

    public boolean isOnTime() {
        Object v = metadata.get("onTime");
        return Boolean.TRUE.equals(v) || "true".equalsIgnoreCase(String.valueOf(v));
    }
}
