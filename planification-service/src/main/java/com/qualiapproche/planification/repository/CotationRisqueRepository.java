package com.qualiapproche.planification.repository;

import com.qualiapproche.planification.entities.CotationRisque;
import com.qualiapproche.planification.enumeration.TypeCotation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface CotationRisqueRepository extends JpaRepository<CotationRisque, UUID> {

    List<CotationRisque> findAllByRisqueIdOrderByCreatedAtDesc(UUID risqueId);

    CotationRisque findFirstByRisqueIdAndTypeOrderByCreatedAtDesc(UUID risqueId, TypeCotation type);

    /** Une cotation de la direction dépasse-t-elle cette échelle ? */
    @Query("select count(c) > 0 from CotationRisque c where c.directionId = :directionId "
            + "and (c.probabilite > :echelle or c.gravite > :echelle)")
    boolean existeAuDela(@Param("directionId") UUID directionId, @Param("echelle") int echelle);
}
