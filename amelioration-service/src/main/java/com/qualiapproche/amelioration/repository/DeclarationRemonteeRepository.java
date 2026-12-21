package com.qualiapproche.amelioration.repository;

import com.qualiapproche.amelioration.entities.DeclarationRemontee;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface DeclarationRemonteeRepository extends JpaRepository<DeclarationRemontee, UUID> {
    List<DeclarationRemontee> findByNonConformiteIdOrderByCreatedAtAsc(UUID nonConformiteId);
}
