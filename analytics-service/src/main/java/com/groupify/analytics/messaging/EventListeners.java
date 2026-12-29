package com.groupify.analytics.messaging;

import com.groupify.analytics.domain.GroupSnapshot;
import com.groupify.analytics.domain.StudentSnapshot;
import com.groupify.analytics.messaging.Events.BadgeAwarded;
import com.groupify.analytics.messaging.Events.ContributionRecorded;
import com.groupify.analytics.messaging.Events.GroupFormed;
import com.groupify.analytics.messaging.Events.StudentProfileUpdated;
import com.groupify.analytics.repository.GroupSnapshotRepository;
import com.groupify.analytics.repository.StudentSnapshotRepository;
import com.groupify.analytics.service.ContributionService;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Consommateurs idempotents : un message rejoué ne fausse pas les statistiques.
 * En cas d'erreur, Spring AMQP réessaie (3 fois) puis envoie le message vers la Dead Letter Queue.
 */
@Component
@ConditionalOnProperty(name = "analytics.messaging.enabled", havingValue = "true")
public class EventListeners {

    private static final Logger log = LoggerFactory.getLogger(EventListeners.class);

    private final StudentSnapshotRepository students;
    private final GroupSnapshotRepository groups;
    private final ContributionService contributions;

    public EventListeners(StudentSnapshotRepository students, GroupSnapshotRepository groups, ContributionService contributions) {
        this.students = students;
        this.groups = groups;
        this.contributions = contributions;
    }

    @RabbitListener(queues = RabbitConfig.Q_PROFILE)
    public void onProfile(StudentProfileUpdated e) {
        if (e.studentId() == null) return;
        StudentSnapshot old = students.findById(e.studentId()).orElse(null);
        students.save(new StudentSnapshot(
                e.studentId(),
                e.displayName() != null ? e.displayName() : old != null ? old.fullName() : e.studentId(),
                e.gpa() != null ? e.gpa() : old != null ? old.gpa() : 0,
                e.skills() != null ? e.skills() : old != null ? old.skills() : null,
                e.clusterId() != null ? e.clusterId() : old != null ? old.clusterId() : null,
                e.classId() != null ? e.classId() : old != null ? old.classId() : null,
                e.promotion() != null ? e.promotion() : old != null ? old.promotion() : null,
                Instant.now()));
    }

    @RabbitListener(queues = RabbitConfig.Q_GROUP)
    public void onGroup(GroupFormed e) {
        if (e.groupId() == null) return;
        groups.save(new GroupSnapshot(e.groupId(), e.courseId(), e.courseCode(), e.projectId(), e.name(),
                e.memberIds(), e.status(), Instant.now()));
    }

    @RabbitListener(queues = RabbitConfig.Q_CONTRIBUTION)
    public void onContribution(ContributionRecorded e) {
        try {
            contributions.record(e.eventId(), e.studentId(), e.groupId(), e.courseId(), e.type(), e.weight(), e.metadata(), e.occurredAt());
        } catch (IllegalArgumentException ex) {
            // message invalide (type inconnu) : inutile de le réessayer
            log.warn("Contribution ignorée ({}): {}", e.eventId(), ex.getMessage());
        }
    }

    @RabbitListener(queues = RabbitConfig.Q_BADGE)
    public void onBadge(BadgeAwarded e) {
        contributions.recordBadge(e.eventId(), e.studentId(), e.groupId(), e.badgeCode(), e.awardedAt());
    }
}
