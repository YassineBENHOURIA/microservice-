package com.groupify.analytics.domain;

import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

/** Copie locale d un badge attribué par la Gamification (événement BadgeAwarded). */
@Document("badge_awards")
public record BadgeAward(
        @Id String id,
        @Indexed(unique = true) String eventId,
        @Indexed String studentId,
        Long groupId,
        String badgeCode,
        Instant awardedAt) {
}
