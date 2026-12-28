package com.qualiapproche.contexte.repository;

import com.qualiapproche.contexte.entities.PlanPriseEnCompte;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;
import java.util.UUID;

public interface PlanPriseEnCompteRepository extends JpaRepository<PlanPriseEnCompte, UUID>, JpaSpecificationExecutor<PlanPriseEnCompte> {

    List<PlanPriseEnCompte> findByExigenceIdAndDirectionId(UUID exigenceId, UUID directionId);

    List<PlanPriseEnCompte> findByPartieInteresseeIdAndDirectionId(UUID piId, UUID directionId);
}
