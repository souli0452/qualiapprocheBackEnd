package com.qualiapproche.planification.repository;

import com.qualiapproche.common.enumeration.StatutRemontee;
import com.qualiapproche.planification.entities.PropositionRemontee;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * La sélection paginée des remontées, poussée en base : direction, statut, délai de qualification.
 *
 * <p>Le hors-délai suit la fiche : la date de qualification sert de jauge dès qu'elle est connue,
 * l'instant présent tant qu'elle ne l'est pas — comme {@code estHorsDelai}.</p>
 */
public final class PropositionRemonteeSpecification {

    private PropositionRemonteeSpecification() {
    }

    /** Les remontées de la direction que ces filtres retiennent, à lire page par page. */
    public static Specification<PropositionRemontee> de(UUID directionId, StatutRemontee statut,
                                                        Boolean horsDelai, Instant maintenant) {
        return (racine, requete, cb) -> {
            List<Predicate> predicats = new ArrayList<>();
            predicats.add(cb.equal(racine.get("directionId"), directionId));
            if (statut != null) {
                predicats.add(cb.equal(racine.get("statut"), statut));
            }
            if (horsDelai != null) {
                Expression<Instant> jauge = cb.coalesce(racine.get("qualifieeLe"), maintenant);
                predicats.add(horsDelai
                        ? cb.greaterThan(jauge, racine.get("echeanceQualificationLe"))
                        : cb.lessThanOrEqualTo(jauge, racine.get("echeanceQualificationLe")));
            }
            return cb.and(predicats.toArray(Predicate[]::new));
        };
    }
}
