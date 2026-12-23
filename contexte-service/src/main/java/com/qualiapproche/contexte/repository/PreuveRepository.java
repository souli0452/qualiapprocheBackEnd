package com.qualiapproche.contexte.repository;

import com.qualiapproche.contexte.entities.Preuve;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface PreuveRepository extends JpaRepository<Preuve, UUID> {

    List<Preuve> findAllByRessourceIdOrderByCreatedAtAsc(UUID ressourceId);

    List<Preuve> findAllByRessourceIdIn(Collection<UUID> ressourceIds);

    boolean existsByRessourceId(UUID ressourceId);
}
