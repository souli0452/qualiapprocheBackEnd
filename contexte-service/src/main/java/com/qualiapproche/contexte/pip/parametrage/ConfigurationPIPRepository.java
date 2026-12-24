package com.qualiapproche.contexte.pip.parametrage;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ConfigurationPIPRepository extends JpaRepository<ConfigurationPIP, UUID> {

    Optional<ConfigurationPIP> findByDirectionId(UUID directionId);
}
