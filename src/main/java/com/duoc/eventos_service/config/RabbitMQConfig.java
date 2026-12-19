package com.duoc.eventos_service.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;

@Configuration
public class RabbitMQConfig {

    // Nombres de los componentes
    public static final String EXCHANGE_NAME = "exchange.tickets";
    public static final String QUEUE_NAME = "cola.tickets";
    public static final String ROUTING_KEY = "routing.tickets";

    public static final String DLX_EXCHANGE_NAME = "dlx.tickets";
    public static final String DLQ_QUEUE_NAME = "dlq.tickets";
    public static final String DLQ_ROUTING_KEY = "dlq.routing.tickets";

    // ==========================================
    // 1. CONFIGURACIÓN DE LA COLA PRINCIPAL
    // ==========================================
    @Bean
    public DirectExchange exchange() {
        return new DirectExchange(EXCHANGE_NAME);
    }

    @Bean
    public Queue queue() {
        // Le decimos a la cola principal que, si un mensaje falla, lo mande al DLX
        return QueueBuilder.durable(QUEUE_NAME)
                .withArgument("x-dead-letter-exchange", DLX_EXCHANGE_NAME)
                .withArgument("x-dead-letter-routing-key", DLQ_ROUTING_KEY)
                .build();
    }

    @Bean
    public Binding binding(Queue queue, DirectExchange exchange) {
        return BindingBuilder.bind(queue).to(exchange).with(ROUTING_KEY);
    }

    // ==========================================
    // 2. CONFIGURACIÓN DE LA DEAD LETTER QUEUE (DLQ)
    // ==========================================
    @Bean
    public DirectExchange dlxExchange() {
        return new DirectExchange(DLX_EXCHANGE_NAME);
    }

    @Bean
    public Queue dlqQueue() {
        return QueueBuilder.durable(DLQ_QUEUE_NAME).build();
    }

    @Bean
    public Binding dlqBinding(Queue dlqQueue, DirectExchange dlxExchange) {
        return BindingBuilder.bind(dlqQueue).to(dlxExchange).with(DLQ_ROUTING_KEY);
    }

    @Bean
    public MessageConverter jsonMessageConverter() {
    return new Jackson2JsonMessageConverter();
}
}