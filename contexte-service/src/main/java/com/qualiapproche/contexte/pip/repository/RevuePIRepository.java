package com.qualiapproche.contexte.pip.repository;

import com.qualiapproche.contexte.pip.entities.RevuePI;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RevuePIRepository extends JpaRepository<RevuePI, UUID> {

    Page<RevuePI> findByDirectionId(UUID directionId, Pageable pageable);

    List<RevuePI> findByPartieInteresseeIdAndDirectionIdOrderByDateRevueDesc(UUID piId, UUID directionId);

    Optional<RevuePI> findByReferenceAndDirectionId(String reference, UUID directionId);
}
