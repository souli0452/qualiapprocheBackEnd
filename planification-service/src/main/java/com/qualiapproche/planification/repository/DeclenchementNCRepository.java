package com.qualiapproche.planification.repository;

import com.qualiapproche.planification.entities.DeclenchementNC;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DeclenchementNCRepository extends JpaRepository<DeclenchementNC, UUID> {

    Optional<DeclenchementNC> findByIndicateurIdAndPeriodeMesureId(UUID indicateurId, UUID periodeMesureId);

    List<DeclenchementNC> findAllByIndicateurIdInOrderByDateDeclenchementDesc(Collection<UUID> indicateurIds);
}
