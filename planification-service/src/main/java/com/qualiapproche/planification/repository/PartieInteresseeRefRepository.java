package com.qualiapproche.planification.repository;

import com.qualiapproche.planification.entities.PartieInteresseeRef;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PartieInteresseeRefRepository extends JpaRepository<PartieInteresseeRef, UUID> {

    Optional<PartieInteresseeRef> findByDirectionIdAndIdExterne(UUID directionId, String idExterne);

    List<PartieInteresseeRef> findAllByDirectionId(UUID directionId);

    List<PartieInteresseeRef> findAllByDirectionIdAndObsoleteFalseOrderByLibelle(UUID directionId);
}
