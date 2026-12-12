package foodrescuetn4das_i2.surprise.health;

import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class SurpriseSchemaHealthIndicator implements HealthIndicator {

    private static final List<String> REQUIRED_TABLES = List.of(
            "surprise_baskets", "basket_orders", "pickup_codes",
            "basket_descriptions", "payment_simulations");

    private final JdbcTemplate jdbcTemplate;

    public SurpriseSchemaHealthIndicator(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public Health health() {
        try {
            List<String> presentTables = jdbcTemplate.queryForList("""
                    SELECT table_name FROM information_schema.tables
                    WHERE table_schema = current_schema() AND table_type = 'BASE TABLE'
                      AND table_name IN ('surprise_baskets', 'basket_orders', 'pickup_codes',
                                         'basket_descriptions', 'payment_simulations')
                    """, String.class);
            List<String> missingTables = REQUIRED_TABLES.stream()
                    .filter(table -> !presentTables.contains(table))
                    .toList();

            if (!missingTables.isEmpty()) {
                return Health.down().withDetail("missingTables", missingTables).build();
            }
            return Health.up().withDetail("requiredTables", REQUIRED_TABLES.size()).build();
        } catch (DataAccessException exception) {
            return Health.down().withDetail("reason", "Database schema is unavailable").build();
        }
    }
}
