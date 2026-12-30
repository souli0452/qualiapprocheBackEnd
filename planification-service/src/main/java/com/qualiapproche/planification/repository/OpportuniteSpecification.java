package com.qualiapproche.planification.repository;

import com.qualiapproche.planification.entities.Opportunite;
import com.qualiapproche.planification.enumeration.StatutOpportunite;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** La sélection paginée du registre des opportunités, poussée en base : direction, processus, statut. */
public final class OpportuniteSpecification {

    private OpportuniteSpecification() {
    }

    /** Les opportunités de la direction, filtrées par processus et statut, à lire page par page. */
    public static Specification<Opportunite> de(UUID directionId, UUID processusId, StatutOpportunite statut) {
        return (racine, requete, cb) -> {
            List<Predicate> predicats = new ArrayList<>();
            predicats.add(cb.equal(racine.get("directionId"), directionId));
            if (processusId != null) {
                predicats.add(cb.equal(racine.get("processusId"), processusId));
            }
            if (statut != null) {
                predicats.add(cb.equal(racine.get("statut"), statut));
            }
            return cb.and(predicats.toArray(Predicate[]::new));
        };
    }
}
