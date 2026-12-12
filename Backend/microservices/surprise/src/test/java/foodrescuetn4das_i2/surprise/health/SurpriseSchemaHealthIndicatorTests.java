package foodrescuetn4das_i2.surprise.health;

import org.junit.jupiter.api.Test;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.Status;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SurpriseSchemaHealthIndicatorTests {

    private final JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
    private final SurpriseSchemaHealthIndicator indicator = new SurpriseSchemaHealthIndicator(jdbcTemplate);

    @Test
    void reportsUpWhenAllFiveTablesExist() {
        when(jdbcTemplate.queryForList(anyString(), eq(String.class))).thenReturn(List.of(
                "surprise_baskets", "basket_orders", "pickup_codes",
                "basket_descriptions", "payment_simulations"));

        Health health = indicator.health();
        assertThat(health.getStatus()).isEqualTo(Status.UP);
        assertThat(health.getDetails()).containsEntry("requiredTables", 5);
    }

    @Test
    void reportsDownAndNamesMissingTables() {
        when(jdbcTemplate.queryForList(anyString(), eq(String.class))).thenReturn(List.of(
                "surprise_baskets", "basket_orders", "pickup_codes", "basket_descriptions"));

        Health health = indicator.health();
        assertThat(health.getStatus()).isEqualTo(Status.DOWN);
        assertThat(health.getDetails()).containsEntry("missingTables", List.of("payment_simulations"));
    }

    @Test
    void reportsDownWhenTheDatabaseCannotBeReached() {
        when(jdbcTemplate.queryForList(anyString(), eq(String.class)))
                .thenThrow(new DataAccessResourceFailureException("Database offline"));

        assertThat(indicator.health().getStatus()).isEqualTo(Status.DOWN);
    }
}
