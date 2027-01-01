package tn.esprit.foodrescue.partner.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.foodrescue.partner.model.PartnerDocument;

import java.util.List;

public interface DocumentRepository extends JpaRepository<PartnerDocument, Long> {
    List<PartnerDocument> findByPartnerIdOrderByUploadedAtDesc(Long partnerId);
    long countByPartnerId(Long partnerId);
    void deleteByPartnerId(Long partnerId);
}
