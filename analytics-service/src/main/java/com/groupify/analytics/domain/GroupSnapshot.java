package com.groupify.analytics.domain;

import java.time.Instant;
import java.util.List;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

/** Copie locale d un groupe (GroupFormed). Seuls les groupes PUBLISHED sont analysés. */
@Document("group_snapshots")
public record GroupSnapshot(
        @Id Long groupId,
        @Indexed Long courseId,
        String courseCode,
        Long projectId,
        String name,
        List<String> memberIds,
        String status,
        Instant formedAt) {

    public GroupSnapshot {
        if (memberIds == null) memberIds = List.of();
        if (status == null) status = "PUBLISHED";
    }
}
