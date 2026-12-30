package com.qualiapproche.contexte.repository;

import com.qualiapproche.contexte.entities.Synthese;
import org.springframework.data.jpa.domain.Specification;

import java.util.UUID;

/** La sélection paginée des synthèses figées, poussée en base : la direction courante seule. */
public final class SyntheseSpecification {

    private SyntheseSpecification() {
    }

    /** Les synthèses de la direction, les plus récentes d'abord, à lire page par page. */
    public static Specification<Synthese> deLaDirection(UUID directionId) {
        return (racine, requete, cb) -> cb.equal(racine.get("directionId"), directionId);
    }
}
