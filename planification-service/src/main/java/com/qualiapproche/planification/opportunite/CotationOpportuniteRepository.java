package com.qualiapproche.planification.opportunite;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface CotationOpportuniteRepository extends JpaRepository<CotationOpportunite, UUID> {

    List<CotationOpportunite> findAllByOpportuniteIdOrderByCreatedAtDesc(UUID opportuniteId);
}
