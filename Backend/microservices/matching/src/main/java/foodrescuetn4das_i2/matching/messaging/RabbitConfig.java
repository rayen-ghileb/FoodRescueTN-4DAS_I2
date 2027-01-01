package foodrescuetn4das_i2.matching.messaging;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableScheduling
public class RabbitConfig {
    /** Shared by all the FoodRescue services. */
    public static final String EXCHANGE = "foodrescue.events";
    public static final String QUEUE = "matching.events";

    @Bean TopicExchange foodRescueEvents() { return new TopicExchange(EXCHANGE); }

    // A message that still fails after the retries is kept in the dead letter queue.
    @Bean Queue matchingQueue() {
        return QueueBuilder.durable(QUEUE).deadLetterExchange("").deadLetterRoutingKey(QUEUE + ".dlq").build();
    }
    @Bean Queue matchingDeadLetters() { return QueueBuilder.durable(QUEUE + ".dlq").build(); }

    @Bean Binding offerPublishedBinding() {
        return BindingBuilder.bind(matchingQueue()).to(foodRescueEvents()).with("offer.published");
    }
}
