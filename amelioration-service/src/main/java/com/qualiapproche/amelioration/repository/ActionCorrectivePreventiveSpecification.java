package com.qualiapproche.amelioration.repository;

import com.qualiapproche.amelioration.entities.ActionCorrectivePreventive;
import org.springframework.data.jpa.domain.Specification;

/** La sélection paginée du registre des actions correctives et préventives : aucun filtre, toute la table page par page. */
public final class ActionCorrectivePreventiveSpecification {

    private ActionCorrectivePreventiveSpecification() {
    }

    /** Toutes les actions correctives et préventives, à lire page par page. Le registre ne se filtre pas. */
    public static Specification<ActionCorrectivePreventive> toutes() {
        return (racine, requete, cb) -> null;
    }
}
