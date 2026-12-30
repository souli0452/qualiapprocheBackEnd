package com.qualiapproche.referentiel.repository;

import com.qualiapproche.common.spec.Filtres;
import com.qualiapproche.referentiel.entities.Produit;
import org.springframework.data.jpa.domain.Specification;

import java.util.List;

/** La sélection paginée du référentiel des produits, poussée en base : recherche libre. */
public final class ProduitSpecification {

    private ProduitSpecification() {
    }

    /** Les produits dont l'un des champs textuels contient le terme, à lire page par page. */
    public static Specification<Produit> de(String recherche) {
        return Filtres.tous(Filtres.contient(
                List.of("libelleProduit", "descriptionProduit"), recherche));
    }
}
