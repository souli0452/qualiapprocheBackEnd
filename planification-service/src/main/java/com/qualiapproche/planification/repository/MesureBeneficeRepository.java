package com.qualiapproche.planification.repository;

import com.qualiapproche.planification.entities.MesureBenefice;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface MesureBeneficeRepository extends JpaRepository<MesureBenefice, UUID> {

    List<MesureBenefice> findAllByOpportuniteIdOrderByMesureLeDescCreatedAtDesc(UUID opportuniteId);

    boolean existsByOpportuniteId(UUID opportuniteId);
}
