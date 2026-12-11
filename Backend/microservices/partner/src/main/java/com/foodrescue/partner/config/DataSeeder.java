package com.foodrescue.partner.config;

import com.foodrescue.partner.model.Partner;
import com.foodrescue.partner.model.PartnerStatus;
import com.foodrescue.partner.model.PartnerType;
import com.foodrescue.partner.repository.PartnerRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.LocalDateTime;

/** Demo data so the validation demo is never empty. Only runs on an empty table. */
@Configuration
public class DataSeeder {

    @Bean
    CommandLineRunner seed(PartnerRepository repo) {
        return args -> {
            if (repo.count() > 0) return;
            repo.save(partner("Boulangerie El Medina", PartnerType.BAKERY, "medina@bakery.tn",
                    "Rue de la Kasbah, Tunis", "Tunis", "1234567A", PartnerStatus.VERIFIED, 82));
            repo.save(partner("Restaurant Dar Zarrouk", PartnerType.RESTAURANT, "contact@darzarrouk.tn",
                    "Sidi Bou Said", "Tunis", "7654321B", PartnerStatus.VERIFIED, 65));
            repo.save(partner("Association Baraka", PartnerType.ASSOCIATION, "baraka@asso.tn",
                    "Avenue Habib Bourguiba, Sfax", "Sfax", "9988776C", PartnerStatus.PENDING, 50));
        };
    }

    private Partner partner(String name, PartnerType type, String email, String address,
                            String governorate, String regNo, PartnerStatus status, int trust) {
        Partner p = new Partner();
        p.setName(name);
        p.setType(type);
        p.setEmail(email);
        p.setAddress(address);
        p.setGovernorate(governorate);
        p.setRegistrationNumber(regNo);
        p.setStatus(status);
        p.setTrustScore(trust);
        if (status == PartnerStatus.VERIFIED) p.setVerifiedAt(LocalDateTime.now());
        return p;
    }
}
