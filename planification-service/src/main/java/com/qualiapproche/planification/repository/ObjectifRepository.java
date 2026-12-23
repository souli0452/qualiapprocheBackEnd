package com.qualiapproche.planification.repository;

import com.qualiapproche.planification.entities.Objectif;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ObjectifRepository extends JpaRepository<Objectif, UUID> {

    List<Objectif> findAllByStructureIdOrderByCodeAsc(UUID structureId);

    List<Objectif> findAllByStructureIdAndExerciceIdOrderByCodeAsc(UUID structureId, UUID exerciceId);

    boolean existsByDirectionIdAndCode(UUID directionId, String code);

    List<Objectif> findAllByDirectionIdAndActifTrue(UUID directionId);

    List<Objectif> findAllByActifTrue();

    /** Tous les objectifs d'un exercice, actifs ou non : le redécoupage de ses périodes les reprend tous. */
    List<Objectif> findAllByExerciceIdOrderByCodeAsc(UUID exerciceId);
}
