package tn.esprit.foodrescue.partner.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import tn.esprit.foodrescue.partner.model.PartnerReview;

import java.util.List;

public interface ReviewRepository extends JpaRepository<PartnerReview, Long> {
    List<PartnerReview> findByPartnerIdOrderByCreatedAtDesc(Long partnerId);
    boolean existsByPartnerIdAndReviewerId(Long partnerId, Long reviewerId);
    long countByPartnerId(Long partnerId);
    void deleteByPartnerId(Long partnerId);

    @Query("select avg(r.rating) from PartnerReview r where r.partner.id = :partnerId")
    Double averageRating(@Param("partnerId") Long partnerId);
}
