package com.qualiapproche.planification.pilotage.resultat;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ResultatMesureRepository extends JpaRepository<ResultatMesure, UUID> {

    Optional<ResultatMesure> findByPeriodeMesureId(UUID periodeMesureId);

    List<ResultatMesure> findAllByPeriodeMesureIdIn(Collection<UUID> periodeMesureIds);

    List<ResultatMesure> findAllByIndicateurIdOrderByDateSaisieAsc(UUID indicateurId);

    List<ResultatMesure> findAllByIndicateurIdInAndStatut(Collection<UUID> indicateurIds, StatutResultat statut);

    List<ResultatMesure> findAllByDirectionIdAndStructureIdAndStatutInOrderByDateSaisieDesc(
            UUID directionId, UUID structureId, Collection<StatutResultat> statuts);

    boolean existsByIndicateurIdAndStatut(UUID indicateurId, StatutResultat statut);

    /** Les résultats d'un exercice encore en suspens : brouillons ou soumis non décidés. */
    @Query("SELECT COUNT(r) FROM ResultatMesure r WHERE r.statut IN :statuts AND r.indicateurId IN "
            + "(SELECT i.id FROM Indicateur i WHERE i.objectifId IN (SELECT o.id FROM Objectif o WHERE o.exerciceId = :exerciceId))")
    long compterDansLExercice(@Param("exerciceId") UUID exerciceId, @Param("statuts") Collection<StatutResultat> statuts);
}
