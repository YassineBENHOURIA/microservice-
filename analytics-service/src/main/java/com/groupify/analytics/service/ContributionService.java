package com.groupify.analytics.service;

import com.groupify.analytics.domain.BadgeAward;
import com.groupify.analytics.domain.ContributionEvent;
import com.groupify.analytics.domain.ContributionType;
import com.groupify.analytics.dto.ContributionRequest;
import com.groupify.analytics.repository.BadgeAwardRepository;
import com.groupify.analytics.repository.ContributionEventRepository;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

/** Enregistrement idempotent des événements (REST ou RabbitMQ) : un même eventId n'est jamais compté deux fois. */
@Service
public class ContributionService {

    private static final Logger log = LoggerFactory.getLogger(ContributionService.class);

    private final ContributionEventRepository events;
    private final BadgeAwardRepository badges;

    public ContributionService(ContributionEventRepository events, BadgeAwardRepository badges) {
        this.events = events;
        this.badges = badges;
    }

    /** @return true si l'événement est nouveau, false si c'est un doublon. */
    public boolean record(String eventId, String studentId, Long groupId, Long courseId, String type, Double weight,
                          java.util.Map<String, Object> metadata, Instant occurredAt) {
        ContributionType t;
        try {
            t = ContributionType.valueOf(type.trim().toUpperCase());
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new IllegalArgumentException("Type de contribution inconnu : " + type);
        }
        ContributionEvent ev = new ContributionEvent(null, eventId, studentId, groupId, courseId, t,
                weight != null ? weight : t.defaultWeight(), metadata, occurredAt != null ? occurredAt : Instant.now());
        try {
            events.insert(ev);
            return true;
        } catch (DuplicateKeyException e) {
            log.debug("Événement {} déjà enregistré, ignoré", eventId);
            return false;
        }
    }

    public void record(ContributionRequest r) {
        if (!record(r.eventId(), r.studentId(), r.groupId(), r.courseId(), r.type(), r.weight(), r.metadata(), r.occurredAt())) {
            throw new ConflictException("Événement déjà enregistré : " + r.eventId());
        }
    }

    public boolean recordBadge(String eventId, String studentId, Long groupId, String badgeCode, Instant awardedAt) {
        try {
            badges.insert(new BadgeAward(null, eventId, studentId, groupId, badgeCode, awardedAt != null ? awardedAt : Instant.now()));
            return true;
        } catch (DuplicateKeyException e) {
            return false;
        }
    }
}
