package com.qualiapproche.planification.repository;

import com.qualiapproche.planification.entities.ActionRisque;

import java.util.List;
import java.util.UUID;

public interface ActionRisqueRepository extends ActionDuRegistreRepository<ActionRisque> {

    List<ActionRisque> findAllByRisqueIdOrderByCreatedAtAsc(UUID risqueId);
}
