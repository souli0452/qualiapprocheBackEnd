package com.qualiapproche.referentiel.repository;

import com.qualiapproche.referentiel.entities.Produit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import static org.assertj.core.api.Assertions.assertThat;

/** La sélection paginée du référentiel des produits : recherche libre et bornes en base. */
@DataJpaTest
class ProduitSpecificationTest {

    @Autowired
    private ProduitRepository depot;

    @Autowired
    private TestEntityManager em;

    @BeforeEach
    void preparer() {
        produit("Farine de mil", "Conditionnement 25 kg");
        produit("Huile de karite", "Flacon 1 L");
        produit("Savon noir", "Savon artisanal");
        em.flush();
    }

    @Test
    @DisplayName("La recherche libre borne la sélection en base")
    void recherche() {
        Page<Produit> page = depot.findAll(ProduitSpecification.de("karite"), PageRequest.of(0, 20));

        assertThat(page.getContent()).extracting(Produit::getLibelleProduit).containsExactly("Huile de karite");
    }

    @Test
    @DisplayName("Le tri et les bornes s'appliquent en base, avec le décompte du total")
    void pagination_et_tri() {
        Page<Produit> premiere = depot.findAll(ProduitSpecification.de(null),
                PageRequest.of(0, 2, Sort.by(Sort.Direction.ASC, "libelleProduit")));

        assertThat(premiere.getContent()).extracting(Produit::getLibelleProduit)
                .containsExactly("Farine de mil", "Huile de karite");
        assertThat(premiere.getTotalElements()).isEqualTo(3);
        assertThat(premiere.getTotalPages()).isEqualTo(2);
        assertThat(premiere.isLast()).isFalse();
    }

    private Produit produit(String libelle, String description) {
        Produit produit = new Produit();
        produit.setLibelleProduit(libelle);
        produit.setDescriptionProduit(description);
        return em.persist(produit);
    }
}
