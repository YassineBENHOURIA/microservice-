package com.groupify.analytics.repository;

import com.groupify.analytics.domain.ContributionEvent;
import java.util.List;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface ContributionEventRepository extends MongoRepository<ContributionEvent, String> {
    List<ContributionEvent> findByCourseId(Long courseId);
}
