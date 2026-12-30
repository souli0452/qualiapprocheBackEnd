package com.qualiapproche.referentiel.repository;

import com.qualiapproche.common.spec.Filtres;
import com.qualiapproche.referentiel.entities.CategorieFichier;
import org.springframework.data.jpa.domain.Specification;

import java.util.List;

/** La sélection paginée du référentiel des catégories de fichier, poussée en base : recherche libre. */
public final class CategorieFichierSpecification {

    private CategorieFichierSpecification() {
    }

    /** Les catégories dont l'un des champs textuels contient le terme, à lire page par page. */
    public static Specification<CategorieFichier> de(String recherche) {
        return Filtres.tous(Filtres.contient(
                List.of("libelleCategorie", "descriptionCategorie"), recherche));
    }
}
