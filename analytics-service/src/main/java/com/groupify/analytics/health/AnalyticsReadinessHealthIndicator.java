package com.groupify.analytics.health;

import org.bson.Document;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Component;

/**
 * Contrôle explicitement que la base utilisée par Analytics répond au ping MongoDB.
 * Le statut est agrégé par Actuator dans /actuator/health puis communiqué à Eureka.
 */
@Component
public class AnalyticsReadinessHealthIndicator implements HealthIndicator {
    private final MongoTemplate mongoTemplate;

    public AnalyticsReadinessHealthIndicator(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    @Override
    public Health health() {
        try {
            Document result = mongoTemplate.executeCommand(new Document("ping", 1));
            Object ok = result.get("ok");
            if (ok instanceof Number number && number.doubleValue() == 1.0d) {
                return Health.up().withDetail("database", "MongoDB").withDetail("check", "ping successful").build();
            }
            return Health.down().withDetail("database", "MongoDB").withDetail("check", "ping failed").build();
        } catch (Exception ex) {
            return Health.down(ex).withDetail("database", "MongoDB").build();
        }
    }
}
