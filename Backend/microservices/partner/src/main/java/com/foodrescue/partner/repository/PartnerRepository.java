package com.foodrescue.partner.repository;

import com.foodrescue.partner.model.Partner;
import com.foodrescue.partner.model.PartnerStatus;
import com.foodrescue.partner.model.PartnerType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface PartnerRepository extends JpaRepository<Partner, Long> {

    Optional<Partner> findByEmailIgnoreCase(String email);

    Optional<Partner> findByRegistrationNumber(String registrationNumber);

    @Query("""
            select p from Partner p
            where (:type is null or p.type = :type)
              and (:status is null or p.status = :status)
              and (:governorate is null or lower(p.governorate) = lower(:governorate))
              and (:q is null or lower(p.name) like lower(concat('%', :q, '%')))
            """)
    Page<Partner> search(@Param("type") PartnerType type,
                         @Param("status") PartnerStatus status,
                         @Param("governorate") String governorate,
                         @Param("q") String q,
                         Pageable pageable);
}
