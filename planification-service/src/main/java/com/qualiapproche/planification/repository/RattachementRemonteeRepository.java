package com.qualiapproche.planification.repository;

import com.qualiapproche.planification.entities.RattachementRemontee;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface RattachementRemonteeRepository extends JpaRepository<RattachementRemontee, UUID> {

    List<RattachementRemontee> findAllByPropositionIdOrderByRattacheLeAsc(UUID propositionId);
}
