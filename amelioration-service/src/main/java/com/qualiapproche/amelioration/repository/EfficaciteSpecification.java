package com.qualiapproche.amelioration.repository;

import com.qualiapproche.amelioration.entities.Efficacite;
import org.springframework.data.jpa.domain.Specification;

/** La sélection paginée du référentiel des efficacités : aucun filtre, toute la table page par page. */
public final class EfficaciteSpecification {

    private EfficaciteSpecification() {
    }

    /** Toutes les efficacités, à lire page par page. Le référentiel ne se filtre pas. */
    public static Specification<Efficacite> toutes() {
        return (racine, requete, cb) -> null;
    }
}
