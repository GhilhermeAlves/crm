package com.becommerce.crm.integration.infrastructure;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.rabbit.config.RetryInterceptorBuilder;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.retry.RejectAndDontRequeueRecoverer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.amqp.SimpleRabbitListenerContainerFactoryConfigurer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Fila dos avisos de saída: cada entrega é uma mensagem. Falhou, tenta de novo com
 * espera crescente (2s, 8s, 32s, 2min, 2min); esgotou, vai para a DLQ.
 */
@Configuration
public class OutboundRabbitTopology {

    public static final String EXCHANGE = "crm.integrations";
    public static final String DLX = "crm.integrations.dlx";
    public static final String QUEUE = "crm.integrations.webhooks";
    public static final String DLQ = QUEUE + ".dlq";
    public static final String ROUTING = "integrations.webhook";

    @Bean
    public DirectExchange integrationsExchange() {
        return new DirectExchange(EXCHANGE, true, false);
    }

    @Bean
    public DirectExchange integrationsDeadLetterExchange() {
        return new DirectExchange(DLX, true, false);
    }

    @Bean
    public Queue integrationsWebhookQueue() {
        return QueueBuilder.durable(QUEUE).deadLetterExchange(DLX).deadLetterRoutingKey(QUEUE).build();
    }

    @Bean
    public Queue integrationsWebhookDlq() {
        return QueueBuilder.durable(DLQ).build();
    }

    @Bean
    public Binding integrationsWebhookBinding() {
        return BindingBuilder.bind(integrationsWebhookQueue()).to(integrationsExchange()).with(ROUTING);
    }

    @Bean
    public Binding integrationsWebhookDlqBinding() {
        return BindingBuilder.bind(integrationsWebhookDlq()).to(integrationsDeadLetterExchange()).with(QUEUE);
    }

    @Bean
    public SimpleRabbitListenerContainerFactory outboundWebhookContainerFactory(
            SimpleRabbitListenerContainerFactoryConfigurer configurer, ConnectionFactory connectionFactory,
            @Value("${integrations.webhooks.max-attempts:6}") int maxAttempts) {
        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        configurer.configure(factory, connectionFactory);
        factory.setConcurrentConsumers(2);
        factory.setMaxConcurrentConsumers(6);
        factory.setAdviceChain(RetryInterceptorBuilder.stateless()
                .maxAttempts(maxAttempts)
                .backOffOptions(2_000, 4.0, 120_000)
                .recoverer(new RejectAndDontRequeueRecoverer())
                .build());
        return factory;
    }
}
