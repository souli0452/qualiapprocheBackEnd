package com.qualiapproche.planification.repository;

import com.qualiapproche.planification.entities.EvaluationIndicateur;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface EvaluationIndicateurRepository extends JpaRepository<EvaluationIndicateur, UUID> {

    List<EvaluationIndicateur> findAllByIndicateurIdOrderByDateDebutAsc(UUID indicateurId);

    List<EvaluationIndicateur> findAllByIndicateurIdInOrderByDateDebutAsc(Collection<UUID> indicateurIds);

    @Modifying
    @Query("DELETE FROM EvaluationIndicateur e WHERE e.indicateurId = :indicateurId")
    int supprimerDeLIndicateur(@Param("indicateurId") UUID indicateurId);
}
