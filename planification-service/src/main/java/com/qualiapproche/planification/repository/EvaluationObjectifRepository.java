package com.qualiapproche.planification.repository;

import com.qualiapproche.planification.entities.EvaluationObjectif;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.UUID;

public interface EvaluationObjectifRepository extends JpaRepository<EvaluationObjectif, UUID> {

    @Modifying
    @Query("DELETE FROM EvaluationObjectif e WHERE e.objectifId IN :objectifIds")
    int supprimerDesObjectifs(@Param("objectifIds") Collection<UUID> objectifIds);
}
