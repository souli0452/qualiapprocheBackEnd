package com.qualiapproche.planification.lien;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface EnjeuRefRepository extends JpaRepository<EnjeuRef, UUID> {

    Optional<EnjeuRef> findByDirectionIdAndIdExterne(UUID directionId, String idExterne);

    List<EnjeuRef> findAllByDirectionId(UUID directionId);

    List<EnjeuRef> findAllByDirectionIdAndObsoleteFalseOrderByLibelle(UUID directionId);
}
