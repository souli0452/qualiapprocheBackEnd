package com.qualiapproche.planification.repository;

import com.qualiapproche.planification.entities.InstantanePerformance;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface InstantanePerformanceRepository extends JpaRepository<InstantanePerformance, UUID> {

    List<InstantanePerformance> findAllByStructureIdAndExerciceIdOrderByDateFinAsc(UUID structureId, UUID exerciceId);

    /** Le dernier instantané exercice entier d'un processus : l'indice affiché dans la liste des processus. */
    Optional<InstantanePerformance> findFirstByDirectionIdAndStructureIdOrderByDateFinDescDateDebutAsc(UUID directionId,
                                                                                                      UUID structureId);

    @Modifying
    @Query("DELETE FROM InstantanePerformance i WHERE i.structureId = :structureId AND i.exerciceId = :exerciceId")
    int supprimerDuProcessus(@Param("structureId") UUID structureId, @Param("exerciceId") UUID exerciceId);
}
