package com.qualiapproche.referentiel.repository;

import com.qualiapproche.common.spec.Filtres;
import com.qualiapproche.referentiel.entities.Departement;
import org.springframework.data.jpa.domain.Specification;

import java.util.List;

/** La sélection paginée du référentiel des départements, poussée en base : recherche libre. */
public final class DepartementSpecification {

    private DepartementSpecification() {
    }

    /** Les départements dont l'un des champs textuels contient le terme, à lire page par page. */
    public static Specification<Departement> de(String recherche) {
        return Filtres.tous(Filtres.contient(
                List.of("libelleDepartement", "descriptionDepartement"), recherche));
    }
}
