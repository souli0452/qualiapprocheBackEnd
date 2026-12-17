package com.qualiapproche.planification.risque;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface RisqueRepository extends JpaRepository<Risque, UUID> {

    boolean existsByDirectionIdAndReference(UUID directionId, String reference);

    List<Risque> findAllByDirectionIdOrderByReferenceDesc(UUID directionId);

    List<Risque> findAllByDirectionIdAndProcessusIdOrderByReferenceDesc(UUID directionId, UUID processusId);

    /** Les risques d'un statut, non archivés, dont la prochaine revue tombe au plus tard ce jour-là. */
    List<Risque> findAllByStatutAndArchiveFalseAndDateProchaineRevueLessThanEqual(StatutRisque statut, java.time.LocalDate jour);
}
