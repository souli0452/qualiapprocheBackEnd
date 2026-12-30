package com.qualiapproche.planification.repository;

import com.qualiapproche.planification.entities.Perimetre;
import com.qualiapproche.planification.enumeration.StatutPerimetre;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** La sélection paginée des périmètres d'analyse, poussée en base : direction, actifs, niveau, recherche libre. */
public final class PerimetreSpecification {

    private PerimetreSpecification() {
    }

    /** Les périmètres de la direction, à lire page par page. */
    public static Specification<Perimetre> de(UUID directionId, StatutPerimetre statut, UUID niveauId, String recherche) {
        return (racine, requete, cb) -> {
            List<Predicate> predicats = new ArrayList<>();
            predicats.add(cb.equal(racine.get("directionId"), directionId));
            if (statut != null) {
                predicats.add(cb.equal(racine.get("statut"), statut));
            }
            if (niveauId != null) {
                predicats.add(cb.equal(racine.get("niveau").get("id"), niveauId));
            }
            if (recherche != null && !recherche.isBlank()) {
                String contient = "%" + recherche.strip().toLowerCase() + "%";
                predicats.add(cb.or(
                        cb.like(cb.lower(racine.get("libelle")), contient),
                        cb.like(cb.lower(racine.get("inclusions")), contient),
                        cb.like(cb.lower(racine.get("exclusions")), contient)));
            }
            return cb.and(predicats.toArray(Predicate[]::new));
        };
    }
}
