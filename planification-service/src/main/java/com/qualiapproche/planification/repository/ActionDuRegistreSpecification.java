package com.qualiapproche.planification.repository;

import com.qualiapproche.common.plan.StatutAction;
import com.qualiapproche.planification.entities.ActionDuRegistre;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.util.UUID;

/** La sélection paginée des actions du registre, poussée en base. */
public final class ActionDuRegistreSpecification {

    private ActionDuRegistreSpecification() {
    }

    /** Les actions confiées à quelqu'un, hors propositions jamais engagées, de sa direction. */
    public static <A extends ActionDuRegistre> Specification<A> miennes(UUID directionId, UUID responsableId) {
        return (racine, requete, cb) -> {
            Predicate direction = cb.equal(racine.get("directionId"), directionId);
            Predicate responsable = cb.equal(racine.get("responsableId"), responsableId);
            Predicate engagee = cb.notEqual(racine.get("statut"), StatutAction.BROUILLON);
            return cb.and(direction, responsable, engagee);
        };
    }
}
