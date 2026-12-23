package com.qualiapproche.planification.repository;

import com.qualiapproche.planification.entities.ActionOpportunite;

import java.util.List;
import java.util.UUID;

public interface ActionOpportuniteRepository extends ActionDuRegistreRepository<ActionOpportunite> {

    List<ActionOpportunite> findAllByOpportuniteIdOrderByCreatedAtAsc(UUID opportuniteId);
}
