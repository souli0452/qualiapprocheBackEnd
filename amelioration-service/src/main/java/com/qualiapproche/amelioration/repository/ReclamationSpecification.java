package com.qualiapproche.amelioration.repository;

import com.qualiapproche.amelioration.entities.Reclamation;
import org.springframework.data.jpa.domain.Specification;

/** La sélection paginée du registre des réclamations : aucun filtre, toute la table page par page. */
public final class ReclamationSpecification {

    private ReclamationSpecification() {
    }

    /** Toutes les réclamations, à lire page par page. Le registre ne se filtre pas. */
    public static Specification<Reclamation> toutes() {
        return (racine, requete, cb) -> null;
    }
}
