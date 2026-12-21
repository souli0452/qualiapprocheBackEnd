package com.qualiapproche.planification.opportunite;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface MesureBeneficeRepository extends JpaRepository<MesureBenefice, UUID> {

    List<MesureBenefice> findAllByOpportuniteIdOrderByMesureLeDescCreatedAtDesc(UUID opportuniteId);

    boolean existsByOpportuniteId(UUID opportuniteId);
}
