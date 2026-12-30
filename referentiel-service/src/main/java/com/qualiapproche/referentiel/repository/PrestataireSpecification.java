package com.qualiapproche.referentiel.repository;

import com.qualiapproche.common.spec.Filtres;
import com.qualiapproche.referentiel.entities.Prestataire;
import org.springframework.data.jpa.domain.Specification;

import java.util.List;

/** La sélection paginée du référentiel des prestataires, poussée en base : recherche libre. */
public final class PrestataireSpecification {

    private PrestataireSpecification() {
    }

    /** Les prestataires dont l'un des champs textuels contient le terme, à lire page par page. */
    public static Specification<Prestataire> de(String recherche) {
        return Filtres.tous(Filtres.contient(
                List.of("nomPrestataire", "adressePrestataire", "emailPrestataire",
                        "contactPrincipalPrestataire", "statutPrestataire"), recherche));
    }
}
