package tn.esprit.foodrescue.partner.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import tn.esprit.foodrescue.partner.model.Partner;
import tn.esprit.foodrescue.partner.model.PartnerStatus;

public interface PartnerRepository extends JpaRepository<Partner, Long>, JpaSpecificationExecutor<Partner> {
    boolean existsByEmailIgnoreCase(String email);
    boolean existsByRegistrationNumber(String registrationNumber);
    boolean existsByEmailIgnoreCaseAndIdNot(String email, Long id);
    boolean existsByRegistrationNumberAndIdNot(String registrationNumber, Long id);
    long countByStatus(PartnerStatus status);
}
