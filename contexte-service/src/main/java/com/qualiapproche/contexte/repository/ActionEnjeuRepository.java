package com.qualiapproche.contexte.repository;

import com.qualiapproche.common.plan.StatutAction;
import com.qualiapproche.contexte.entities.ActionEnjeu;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface ActionEnjeuRepository extends JpaRepository<ActionEnjeu, UUID>, JpaSpecificationExecutor<ActionEnjeu> {

    List<ActionEnjeu> findAllByEnjeuIdOrderByCreatedAtAsc(UUID enjeuId);

    List<ActionEnjeu> findAllByDirectionIdAndStatutNotIn(UUID directionId, Collection<StatutAction> statuts);

    /** Les actions que quelqu'un doit encore réaliser : celles que les rappels et les relances visent. */
    List<ActionEnjeu> findAllByStatutIn(Collection<StatutAction> statuts);

    List<ActionEnjeu> findAllByDirectionIdAndStatutIn(UUID directionId, Collection<StatutAction> statuts);

    boolean existsByEnjeuIdAndStatutIn(UUID enjeuId, Collection<StatutAction> statuts);
}
