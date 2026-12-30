package com.qualiapproche.referentiel.repository;

import com.qualiapproche.common.spec.Filtres;
import com.qualiapproche.referentiel.entities.Exigence;
import org.springframework.data.jpa.domain.Specification;

import java.util.List;

/** La sélection paginée du référentiel des exigences, poussée en base : recherche libre. */
public final class ExigenceSpecification {

    private ExigenceSpecification() {
    }

    /** Les exigences dont l'un des champs textuels contient le terme, à lire page par page. */
    public static Specification<Exigence> de(String recherche) {
        return Filtres.tous(Filtres.contient(
                List.of("libelleExigence", "descriptionExigence", "statut"), recherche));
    }
}
