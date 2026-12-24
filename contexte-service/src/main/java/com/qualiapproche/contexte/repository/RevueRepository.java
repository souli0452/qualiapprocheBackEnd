package com.qualiapproche.contexte.repository;

import com.qualiapproche.contexte.entities.Revue;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RevueRepository extends JpaRepository<Revue, UUID> {

    /** La revue en cours d'un enjeu : il n'en a jamais deux. */
    Optional<Revue> findByEnjeuIdAndDateClotureIsNull(UUID enjeuId);

    List<Revue> findAllByEnjeuIdOrderByCreatedAtDesc(UUID enjeuId);

    List<Revue> findAllByDirectionIdAndDateClotureIsNull(UUID directionId);
}
