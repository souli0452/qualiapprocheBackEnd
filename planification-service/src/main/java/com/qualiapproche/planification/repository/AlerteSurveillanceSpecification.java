package com.qualiapproche.planification.repository;

import com.qualiapproche.planification.entities.AlerteSurveillance;
import com.qualiapproche.planification.enumeration.StatutAlerteSurveillance;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** La sélection paginée des alertes de surveillance, poussée en base : direction et statut. */
public final class AlerteSurveillanceSpecification {

    private AlerteSurveillanceSpecification() {
    }

    /** Les alertes de la direction au statut demandé, à lire page par page. */
    public static Specification<AlerteSurveillance> de(UUID directionId, StatutAlerteSurveillance statut) {
        return (racine, requete, cb) -> {
            List<Predicate> predicats = new ArrayList<>();
            predicats.add(cb.equal(racine.get("directionId"), directionId));
            if (statut != null) {
                predicats.add(cb.equal(racine.get("statut"), statut));
            }
            return cb.and(predicats.toArray(Predicate[]::new));
        };
    }
}
