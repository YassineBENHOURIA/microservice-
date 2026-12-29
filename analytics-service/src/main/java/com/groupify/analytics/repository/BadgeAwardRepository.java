package com.groupify.analytics.repository;

import com.groupify.analytics.domain.BadgeAward;
import java.util.Collection;
import java.util.List;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface BadgeAwardRepository extends MongoRepository<BadgeAward, String> {
    List<BadgeAward> findByStudentIdIn(Collection<String> studentIds);
}
