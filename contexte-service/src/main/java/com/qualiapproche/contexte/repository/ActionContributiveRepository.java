package com.qualiapproche.contexte.repository;

import com.qualiapproche.contexte.entities.ActionContributive;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ActionContributiveRepository extends JpaRepository<ActionContributive, UUID> {

    List<ActionContributive> findAllByEnjeuIdOrderByCreatedAtAsc(UUID enjeuId);

    Optional<ActionContributive> findByEnjeuIdAndActionId(UUID enjeuId, UUID actionId);

    boolean existsByEnjeuIdAndActionId(UUID enjeuId, UUID actionId);
}
