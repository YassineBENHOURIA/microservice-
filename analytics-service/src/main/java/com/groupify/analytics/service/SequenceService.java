package com.groupify.analytics.service;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoOperations;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;

/** Identifiants numériques auto-incrémentés (le front attend un id numérique pour les rapports). */
@Component
public class SequenceService {

    public record Counter(@Id String id, long seq) {}

    private final MongoOperations mongo;

    public SequenceService(MongoOperations mongo) { this.mongo = mongo; }

    public long next(String name) {
        Counter c = mongo.findAndModify(Query.query(Criteria.where("_id").is(name)), new Update().inc("seq", 1),
                FindAndModifyOptions.options().returnNew(true).upsert(true), Counter.class, "counters");
        return c == null ? 1 : c.seq();
    }
}
