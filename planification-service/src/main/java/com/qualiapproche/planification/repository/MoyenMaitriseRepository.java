package com.qualiapproche.planification.repository;

import com.qualiapproche.planification.entities.MoyenMaitrise;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface MoyenMaitriseRepository extends JpaRepository<MoyenMaitrise, UUID> {

    List<MoyenMaitrise> findAllByRisqueIdOrderByCreatedAtAsc(UUID risqueId);

    List<MoyenMaitrise> findAllByRisqueIdIn(Collection<UUID> risqueIds);
}
