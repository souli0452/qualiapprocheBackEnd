package com.qualiapproche.planification.repository;

import com.qualiapproche.planification.entities.Indicateur;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface IndicateurRepository extends JpaRepository<Indicateur, UUID> {

    List<Indicateur> findAllByObjectifIdOrderByCodeAsc(UUID objectifId);

    List<Indicateur> findAllByObjectifIdInOrderByCodeAsc(Collection<UUID> objectifIds);

    long countByObjectifIdAndActifTrue(UUID objectifId);

    boolean existsByDirectionIdAndCode(UUID directionId, String code);

    List<Indicateur> findAllByDirectionIdAndStructureIdAndActifTrueOrderByCodeAsc(UUID directionId, UUID structureId);

    List<Indicateur> findAllByDirectionIdAndResponsableMesureIdAndActifTrueOrderByCodeAsc(UUID directionId, String responsableMesureId);

    List<Indicateur> findAllByDirectionIdAndAutoriteValidationIdOrderByCodeAsc(UUID directionId, String autoriteValidationId);
}
