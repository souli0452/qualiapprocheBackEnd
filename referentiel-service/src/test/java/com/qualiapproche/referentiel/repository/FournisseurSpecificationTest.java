package com.qualiapproche.referentiel.repository;

import com.qualiapproche.referentiel.entities.Fournisseur;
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

/** La sélection paginée du référentiel des fournisseurs : recherche libre et bornes en base. */
@DataJpaTest
class FournisseurSpecificationTest {

    @Autowired
    private FournisseurRepository depot;

    @Autowired
    private TestEntityManager em;

    @BeforeEach
    void preparer() {
        fournisseur("Alpha", "alpha@exemple.bf");
        fournisseur("Beta", "beta@exemple.bf");
        fournisseur("Gamma", "contact@gamma.bf");
        em.flush();
    }

    @Test
    @DisplayName("La recherche libre borne la sélection en base")
    void recherche() {
        Page<Fournisseur> page = depot.findAll(FournisseurSpecification.de("exemple"), PageRequest.of(0, 20));

        assertThat(page.getContent()).extracting(Fournisseur::getNom).containsExactlyInAnyOrder("Alpha", "Beta");
    }

    @Test
    @DisplayName("Le tri et les bornes s'appliquent en base, avec le décompte du total")
    void pagination_et_tri() {
        Page<Fournisseur> premiere = depot.findAll(FournisseurSpecification.de(null),
                PageRequest.of(0, 2, Sort.by(Sort.Direction.DESC, "nom")));

        assertThat(premiere.getContent()).extracting(Fournisseur::getNom).containsExactly("Gamma", "Beta");
        assertThat(premiere.getTotalElements()).isEqualTo(3);
        assertThat(premiere.getTotalPages()).isEqualTo(2);
        assertThat(premiere.isLast()).isFalse();
    }

    private Fournisseur fournisseur(String nom, String email) {
        Fournisseur fournisseur = new Fournisseur();
        fournisseur.setNom(nom);
        fournisseur.setEmail(email);
        return em.persist(fournisseur);
    }
}
