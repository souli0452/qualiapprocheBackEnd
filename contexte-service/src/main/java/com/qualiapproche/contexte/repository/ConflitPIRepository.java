package com.qualiapproche.contexte.repository;

import com.qualiapproche.contexte.entities.ConflitPI;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ConflitPIRepository extends JpaRepository<ConflitPI, UUID>, JpaSpecificationExecutor<ConflitPI> {

    List<ConflitPI> findByPartieInteresseeIdAndDirectionId(UUID piId, UUID directionId);

    Optional<ConflitPI> findByReferenceAndDirectionId(String reference, UUID directionId);

    List<ConflitPI> findByDirectionIdAndClotureAndArbitrageDirectionRequis(
            UUID directionId, boolean cloture, boolean arbitrage);
}
