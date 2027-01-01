package foodrescuetn4das_i2.user.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Queue of this service on the exchange shared by all the FoodRescue services. */
@Configuration
public class RabbitConfig {
    public static final String QUEUE = "notification.events";
    public static final String MATCH_CONFIRMED = "match.confirmed";
    public static final String DRIVER_ASSIGNED = "driver.assigned";

    @Bean
    TopicExchange foodRescueEvents() { return new TopicExchange("foodrescue.events"); }

    @Bean
    Queue notificationQueue() {
        // A message that still fails after the retries is kept in the dead letter queue.
        return QueueBuilder.durable(QUEUE).deadLetterExchange("").deadLetterRoutingKey(QUEUE + ".dlq").build();
    }

    @Bean
    Queue notificationDeadLetters() { return QueueBuilder.durable(QUEUE + ".dlq").build(); }

    @Bean
    Binding matchConfirmedBinding() {
        return BindingBuilder.bind(notificationQueue()).to(foodRescueEvents()).with(MATCH_CONFIRMED);
    }

    @Bean
    Binding driverAssignedBinding() {
        return BindingBuilder.bind(notificationQueue()).to(foodRescueEvents()).with(DRIVER_ASSIGNED);
    }
}
