package com.groupify.analytics.repository;

import com.groupify.analytics.domain.GroupSnapshot;
import java.util.List;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface GroupSnapshotRepository extends MongoRepository<GroupSnapshot, Long> {
    List<GroupSnapshot> findByCourseIdAndStatus(Long courseId, String status);
    List<GroupSnapshot> findByStatus(String status);
}
