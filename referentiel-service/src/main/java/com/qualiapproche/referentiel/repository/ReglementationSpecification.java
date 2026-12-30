package com.qualiapproche.referentiel.repository;

import com.qualiapproche.common.spec.Filtres;
import com.qualiapproche.referentiel.entities.Reglementation;
import org.springframework.data.jpa.domain.Specification;

import java.util.List;

/** La sélection paginée du référentiel des réglementations, poussée en base : recherche libre. */
public final class ReglementationSpecification {

    private ReglementationSpecification() {
    }

    /** Les réglementations dont l'un des champs textuels contient le terme, à lire page par page. */
    public static Specification<Reglementation> de(String recherche) {
        return Filtres.tous(Filtres.contient(
                List.of("nomReglementation", "descriptionReglementation", "organismeReglementation"), recherche));
    }
}
