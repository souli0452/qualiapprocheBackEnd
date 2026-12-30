package com.qualiapproche.evaluation.repository;

import com.qualiapproche.evaluation.entities.RapportGlobal;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface RapportGlobalRepository extends JpaRepository<RapportGlobal, UUID>, JpaSpecificationExecutor<RapportGlobal> {
}
