package com.qualiapproche.contexte.pip.repository;

import com.qualiapproche.contexte.pip.entities.PlanPriseEnCompte;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface PlanPriseEnCompteRepository extends JpaRepository<PlanPriseEnCompte, UUID> {

    Page<PlanPriseEnCompte> findByDirectionId(UUID directionId, Pageable pageable);

    List<PlanPriseEnCompte> findByExigenceIdAndDirectionId(UUID exigenceId, UUID directionId);

    List<PlanPriseEnCompte> findByPartieInteresseeIdAndDirectionId(UUID piId, UUID directionId);
}
