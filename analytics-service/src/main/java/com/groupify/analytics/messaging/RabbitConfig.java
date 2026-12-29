package com.groupify.analytics.messaging;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Topologie RabbitMQ : une file par type d'événement, toutes reliées à une Dead Letter Queue. Activée par analytics.messaging.enabled=true. */
@Configuration
@ConditionalOnProperty(name = "analytics.messaging.enabled", havingValue = "true")
public class RabbitConfig {

    public static final String EXCHANGE = "groupify.events";
    public static final String DLX = "groupify.events.dlx";
    public static final String Q_PROFILE = "analytics.profile";
    public static final String Q_GROUP = "analytics.group";
    public static final String Q_CONTRIBUTION = "analytics.contribution";
    public static final String Q_BADGE = "analytics.badge";
    public static final String Q_DEAD = "analytics.dead";

    @Bean TopicExchange eventsExchange() { return new TopicExchange(EXCHANGE, true, false); }
    @Bean DirectExchange deadLetterExchange() { return new DirectExchange(DLX, true, false); }

    @Bean Queue deadQueue() { return QueueBuilder.durable(Q_DEAD).build(); }
    @Bean Binding deadBinding() { return BindingBuilder.bind(deadQueue()).to(deadLetterExchange()).with(Q_DEAD); }

    private Queue q(String name) {
        return QueueBuilder.durable(name).deadLetterExchange(DLX).deadLetterRoutingKey(Q_DEAD).build();
    }

    @Bean Queue profileQueue() { return q(Q_PROFILE); }
    @Bean Queue groupQueue() { return q(Q_GROUP); }
    @Bean Queue contributionQueue() { return q(Q_CONTRIBUTION); }
    @Bean Queue badgeQueue() { return q(Q_BADGE); }

    @Bean Binding profileBinding() { return BindingBuilder.bind(profileQueue()).to(eventsExchange()).with("profile.updated"); }
    @Bean Binding groupBinding() { return BindingBuilder.bind(groupQueue()).to(eventsExchange()).with("group.formed"); }
    @Bean Binding contributionBinding() { return BindingBuilder.bind(contributionQueue()).to(eventsExchange()).with("contribution.recorded"); }
    @Bean Binding deliverableBinding() { return BindingBuilder.bind(contributionQueue()).to(eventsExchange()).with("deliverable.submitted"); }
    @Bean Binding badgeBinding() { return BindingBuilder.bind(badgeQueue()).to(eventsExchange()).with("badge.awarded"); }

    @Bean MessageConverter jsonMessageConverter() { return new Jackson2JsonMessageConverter(); }
}
