package com.qualiapproche.contexte.pip.repository;

import com.qualiapproche.contexte.pip.entities.ConflitPI;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ConflitPIRepository extends JpaRepository<ConflitPI, UUID> {

    Page<ConflitPI> findByDirectionId(UUID directionId, Pageable pageable);

    List<ConflitPI> findByPartieInteresseeIdAndDirectionId(UUID piId, UUID directionId);

    Optional<ConflitPI> findByReferenceAndDirectionId(String reference, UUID directionId);

    List<ConflitPI> findByDirectionIdAndClotureAndArbitrageDirectionRequis(
            UUID directionId, boolean cloture, boolean arbitrage);
}
