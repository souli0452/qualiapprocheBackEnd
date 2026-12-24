package com.qualiapproche.contexte.pip.repository;

import com.qualiapproche.contexte.pip.entities.CampagneEcoute;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface CampagneEcouteRepository extends JpaRepository<CampagneEcoute, UUID> {

    Page<CampagneEcoute> findByDirectionId(UUID directionId, Pageable pageable);
}
