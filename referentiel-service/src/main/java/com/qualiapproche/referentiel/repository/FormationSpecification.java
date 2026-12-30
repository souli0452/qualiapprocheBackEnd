package com.qualiapproche.referentiel.repository;

import com.qualiapproche.common.spec.Filtres;
import com.qualiapproche.referentiel.entities.Formation;
import org.springframework.data.jpa.domain.Specification;

import java.util.List;

/** La sélection paginée du référentiel des formations, poussée en base : recherche libre. */
public final class FormationSpecification {

    private FormationSpecification() {
    }

    /** Les formations dont l'un des champs textuels contient le terme, à lire page par page. */
    public static Specification<Formation> de(String recherche) {
        return Filtres.tous(Filtres.contient(
                List.of("libelleFormation", "descriptionFormation", "statut"), recherche));
    }
}
