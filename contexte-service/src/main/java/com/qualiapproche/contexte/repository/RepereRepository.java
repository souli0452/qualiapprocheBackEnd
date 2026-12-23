package com.qualiapproche.contexte.repository;

import com.qualiapproche.contexte.entities.Repere;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RepereRepository extends JpaRepository<Repere, UUID> {

    List<Repere> findAllByDirectionIdOrderByNatureAscOrdreAscCodeAsc(UUID directionId);

    List<Repere> findAllByDirectionIdAndIdIn(UUID directionId, Collection<UUID> ids);

    Optional<Repere> findByIdAndDirectionId(UUID id, UUID directionId);
}
