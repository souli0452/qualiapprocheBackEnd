package com.qualiapproche.contexte.pip.repository;

import com.qualiapproche.contexte.pip.entities.ActionBrouillonPI;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ActionBrouillonPIRepository extends JpaRepository<ActionBrouillonPI, UUID> {

    Page<ActionBrouillonPI> findByPartieInteresseeIdAndDirectionId(UUID partieInteresseeId, UUID directionId, Pageable pageable);

    List<ActionBrouillonPI> findByExigenceIdAndDirectionId(UUID exigenceId, UUID directionId);

    long countByDirectionId(UUID directionId);
}
