package tn.esprit.foodrescue.partner.config;

import tn.esprit.foodrescue.partner.model.PartnerStatus;
import tn.esprit.foodrescue.partner.repository.PartnerRepository;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.binder.MeterBinder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Business metric for Grafana: number of partners in each status. */
@Configuration
public class PartnerMetrics {

    @Bean
    MeterBinder partnersByStatus(PartnerRepository repository) {
        return registry -> {
            for (PartnerStatus status : PartnerStatus.values()) {
                Gauge.builder("foodrescue.partners", repository, r -> r.countByStatus(status))
                        .tag("status", status.name())
                        .register(registry);
            }
        };
    }
}
