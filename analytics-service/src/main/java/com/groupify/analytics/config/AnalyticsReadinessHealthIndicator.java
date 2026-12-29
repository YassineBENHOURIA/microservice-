package com.groupify.analytics.config;

import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Component;

/** Vérifie réellement que MongoDB répond à un ping, en complément du health indicator Mongo standard. */
@Component
public class AnalyticsReadinessHealthIndicator implements HealthIndicator {
    private final MongoTemplate mongoTemplate;

    public AnalyticsReadinessHealthIndicator(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    @Override
    public Health health() {
        try {
            mongoTemplate.getDb().runCommand(new org.bson.Document("ping", 1));
            return Health.up().withDetail("component", "analytics-readiness")
                    .withDetail("database", "MongoDB").build();
        } catch (Exception ex) {
            return Health.down().withDetail("component", "analytics-readiness")
                    .withDetail("database", "MongoDB")
                    .withDetail("reason", ex.getClass().getSimpleName()).build();
        }
    }
}
