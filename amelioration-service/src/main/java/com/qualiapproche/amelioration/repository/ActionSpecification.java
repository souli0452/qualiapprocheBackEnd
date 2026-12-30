package com.qualiapproche.amelioration.repository;

import com.qualiapproche.amelioration.entities.Action;
import org.springframework.data.jpa.domain.Specification;

/** La sélection paginée du référentiel des actions : aucun filtre, toute la table page par page. */
public final class ActionSpecification {

    private ActionSpecification() {
    }

    /** Toutes les actions, à lire page par page. Le référentiel ne se filtre pas. */
    public static Specification<Action> toutes() {
        return (racine, requete, cb) -> null;
    }
}
