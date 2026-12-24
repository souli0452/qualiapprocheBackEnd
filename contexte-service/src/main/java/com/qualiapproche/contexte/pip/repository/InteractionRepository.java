package com.qualiapproche.contexte.pip.repository;

import com.qualiapproche.contexte.pip.entities.Interaction;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface InteractionRepository extends JpaRepository<Interaction, UUID> {

    Page<Interaction> findByDirectionId(UUID directionId, Pageable pageable);

    List<Interaction> findByPartieInteresseeIdAndDirectionIdOrderByDateInteractionDesc(UUID piId, UUID directionId);

    List<Interaction> findByCampagneIdAndDirectionId(UUID campagneId, UUID directionId);
}
