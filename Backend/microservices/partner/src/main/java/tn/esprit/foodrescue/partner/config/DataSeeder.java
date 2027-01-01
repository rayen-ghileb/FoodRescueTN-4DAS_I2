package tn.esprit.foodrescue.partner.config;

import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import tn.esprit.foodrescue.partner.dto.DocumentRequest;
import tn.esprit.foodrescue.partner.dto.PartnerRequest;
import tn.esprit.foodrescue.partner.model.DocumentType;
import tn.esprit.foodrescue.partner.model.PartnerCategory;
import tn.esprit.foodrescue.partner.model.PartnerRole;
import tn.esprit.foodrescue.partner.repository.PartnerRepository;
import tn.esprit.foodrescue.partner.service.PartnerService;

/** Inserts demo data so the service is not empty during the demo. */
@Component
public class DataSeeder implements CommandLineRunner {

    private final PartnerRepository repository;
    private final PartnerService service;

    public DataSeeder(PartnerRepository repository, PartnerService service) {
        this.repository = repository;
        this.service = service;
    }

    @Override
    public void run(String... args) {
        if (repository.count() > 0) return;

        var bakery = service.register(new PartnerRequest(null, "Boulangerie El Baraka", PartnerRole.DONOR,
                PartnerCategory.BAKERY, "contact@elbaraka.tn", "+21671000111", "12 Rue de Marseille", "Tunis",
                "Tunis", "RC-B1234562024", "Sami Trabelsi", "Neighbourhood bakery with daily surplus bread."));
        service.addDocument(bakery.id(), new DocumentRequest(DocumentType.COMMERCIAL_REGISTER, "rc-baraka.pdf", null));
        service.verify(bakery.id());

        var charity = service.register(new PartnerRequest(null, "Association Soutien Ariana", PartnerRole.BENEFICIARY,
                PartnerCategory.ASSOCIATION, "info@soutien-ariana.tn", "+21671000222", "5 Avenue Habib Bourguiba",
                "Ariana", "Ariana", "ASSO-2021-0456", "Mouna Gharbi", "Distributes meals to families in need."));
        service.addDocument(charity.id(), new DocumentRequest(DocumentType.ASSOCIATION_LICENSE, "licence.pdf", null));
        service.verify(charity.id());

        service.register(new PartnerRequest(null, "Supermarché Médina", PartnerRole.DONOR,
                PartnerCategory.SUPERMARKET, "rh@medina-market.tn", "+21671000333", "Zone Industrielle", "Sousse",
                "Sousse", "RC-B9876542023", "Karim Ben Ali", "Supermarket chain, pending verification."));
    }
}
