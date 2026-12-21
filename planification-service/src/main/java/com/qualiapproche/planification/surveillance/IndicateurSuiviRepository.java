package com.qualiapproche.planification.surveillance;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface IndicateurSuiviRepository extends JpaRepository<IndicateurSuivi, UUID> {

    List<IndicateurSuivi> findAllByDirectionIdAndRisqueIdOrderByLibelle(UUID directionId, UUID risqueId);

    List<IndicateurSuivi> findAllByActifTrueAndProchaineMesureDueLessThanEqual(LocalDate jour);
}
