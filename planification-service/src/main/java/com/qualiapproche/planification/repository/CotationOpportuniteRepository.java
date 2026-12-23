package com.qualiapproche.planification.repository;

import com.qualiapproche.planification.entities.CotationOpportunite;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface CotationOpportuniteRepository extends JpaRepository<CotationOpportunite, UUID> {

    List<CotationOpportunite> findAllByOpportuniteIdOrderByCreatedAtDesc(UUID opportuniteId);
}
