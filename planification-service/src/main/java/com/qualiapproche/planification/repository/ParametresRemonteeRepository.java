package com.qualiapproche.planification.repository;

import com.qualiapproche.planification.entities.ParametresRemontee;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ParametresRemonteeRepository extends JpaRepository<ParametresRemontee, UUID> {

    Optional<ParametresRemontee> findByDirectionId(UUID directionId);
}
