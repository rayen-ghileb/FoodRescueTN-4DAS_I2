package foodrescuetn4das_i2.surprise.messaging;

import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableScheduling
public class RabbitConfig {

    /** Shared by all the FoodRescue services. */
    public static final String EXCHANGE = "foodrescue.events";

    @Bean
    TopicExchange foodRescueEvents() {
        return new TopicExchange(EXCHANGE);
    }
}
