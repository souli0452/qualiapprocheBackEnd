package com.qualiapproche.contexte.pip.repository;

import com.qualiapproche.contexte.pip.entities.PriseEnCompte;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PriseEnCompteRepository extends JpaRepository<PriseEnCompte, UUID> {

    List<PriseEnCompte> findByExigenceId(UUID exigenceId);

    Optional<PriseEnCompte> findByExigenceIdAndDirectionId(UUID exigenceId, UUID directionId);

    Page<PriseEnCompte> findByPartieInteresseeIdAndDirectionId(UUID partieInteresseeId, UUID directionId, Pageable pageable);

    boolean existsByExigenceIdAndDirectionId(UUID exigenceId, UUID directionId);
}
