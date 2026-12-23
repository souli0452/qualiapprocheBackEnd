package com.qualiapproche.planification.repository;

import com.qualiapproche.planification.entities.PieceDAction;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface PieceDActionRepository extends JpaRepository<PieceDAction, UUID> {

    List<PieceDAction> findAllByActionIdOrderByCreatedAtAsc(UUID actionId);

    List<PieceDAction> findAllByActionIdIn(Collection<UUID> actionIds);
}
