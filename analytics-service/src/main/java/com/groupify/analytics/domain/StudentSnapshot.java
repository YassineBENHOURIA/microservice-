package com.groupify.analytics.domain;

import java.time.Instant;
import java.util.Map;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

/** Copie locale minimale d un profil étudiant (StudentProfileUpdated) : le service reste autonome en cas de panne. */
@Document("student_snapshots")
public record StudentSnapshot(
        @Id String studentId,
        String fullName,
        double gpa,
        Map<String, Integer> skills,
        Integer clusterId,
        @Indexed String classId,
        @Indexed String promotion,
        Instant syncedAt) {

    public StudentSnapshot {
        if (skills == null) skills = Map.of();
    }
}
