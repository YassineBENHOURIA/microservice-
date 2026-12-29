package com.groupify.analytics.repository;

import com.groupify.analytics.domain.StudentSnapshot;
import java.util.List;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface StudentSnapshotRepository extends MongoRepository<StudentSnapshot, String> {
    List<StudentSnapshot> findByPromotion(String promotion);
    List<StudentSnapshot> findByClassId(String classId);
}
