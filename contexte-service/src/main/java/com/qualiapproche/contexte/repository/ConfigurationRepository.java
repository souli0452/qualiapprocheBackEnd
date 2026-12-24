package com.qualiapproche.contexte.repository;

import com.qualiapproche.contexte.entities.ConfigurationEnjeux;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ConfigurationRepository extends JpaRepository<ConfigurationEnjeux, UUID> {

    Optional<ConfigurationEnjeux> findByDirectionId(UUID directionId);

    List<ConfigurationEnjeux> findAllByRecapitulatifQuotidienTrue();
}
