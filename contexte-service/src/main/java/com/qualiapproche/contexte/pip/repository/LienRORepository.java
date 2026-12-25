package com.qualiapproche.contexte.pip.repository;

import com.qualiapproche.contexte.pip.entities.LienRO;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface LienRORepository extends JpaRepository<LienRO, UUID> {

    List<LienRO> findByPartieInteresseeIdAndDirectionId(UUID partieInteresseeId, UUID directionId);

    List<LienRO> findByRisqueOpportuniteIdAndDirectionId(UUID risqueOpportuniteId, UUID directionId);

    boolean existsByPartieInteresseeIdAndRisqueOpportuniteIdAndDirectionId(UUID partieInteresseeId, UUID risqueOpportuniteId, UUID directionId);
}
