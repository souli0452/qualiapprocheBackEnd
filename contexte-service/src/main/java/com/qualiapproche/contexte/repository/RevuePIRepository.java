package com.qualiapproche.contexte.repository;

import com.qualiapproche.contexte.entities.RevuePI;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RevuePIRepository extends JpaRepository<RevuePI, UUID>, JpaSpecificationExecutor<RevuePI> {

    List<RevuePI> findByPartieInteresseeIdAndDirectionIdOrderByDateRevueDesc(UUID piId, UUID directionId);

    Optional<RevuePI> findByReferenceAndDirectionId(String reference, UUID directionId);
}
