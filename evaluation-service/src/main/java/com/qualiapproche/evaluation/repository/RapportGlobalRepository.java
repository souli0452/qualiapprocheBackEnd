package com.qualiapproche.evaluation.repository;

import com.qualiapproche.evaluation.entities.RapportGlobal;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface RapportGlobalRepository extends JpaRepository<RapportGlobal, UUID> {

    List<RapportGlobal> findAllByDirectionIdOrderByCreatedAtDesc(UUID directionId);
}
