package com.groupify.analytics.repository;

import com.groupify.analytics.domain.ReportDoc;
import java.util.List;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface ReportRepository extends MongoRepository<ReportDoc, Long> {
    List<ReportDoc> findAllByOrderByIdDesc();
    List<ReportDoc> findByRequestedByOrderByIdDesc(String requestedBy);
}
