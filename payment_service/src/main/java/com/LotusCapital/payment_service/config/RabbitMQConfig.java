package com.LotusCapital.payment_service.config;

import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.amqp.core.Queue;

@Configuration
public class RabbitMQConfig {
    @Bean
    public Queue subscriptionQueue() {
        return new Queue("subscription_updates_queue", true); // true = durable (ne disparait pas au reboot)
    }

    // Queue pour le Service Notification (Définie dans le cahier des charges) [cite: 89]
    @Bean
    public Queue notificationQueue() {
        return new Queue("user_notifications_queue", true);
    }

    // Convertisseur pour envoyer du JSON propre au lieu de Java illisible
    @Bean
    public Jackson2JsonMessageConverter producerJackson2MessageConverter() {
        return new Jackson2JsonMessageConverter();
    }
}
