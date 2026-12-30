package com.qualiapproche.referentiel.repository;

import com.qualiapproche.common.spec.Filtres;
import com.qualiapproche.referentiel.entities.Fournisseur;
import org.springframework.data.jpa.domain.Specification;

import java.util.List;

/** La sélection paginée du référentiel des fournisseurs, poussée en base : recherche libre. */
public final class FournisseurSpecification {

    private FournisseurSpecification() {
    }

    /** Les fournisseurs dont l'un des champs textuels contient le terme, à lire page par page. */
    public static Specification<Fournisseur> de(String recherche) {
        return Filtres.tous(Filtres.contient(
                List.of("nom", "adresse", "email", "contactPrincipal", "statut"), recherche));
    }
}
