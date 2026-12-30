package com.qualiapproche.referentiel.repository;

import com.qualiapproche.referentiel.entities.CategorieFichier;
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

/** La sélection paginée du référentiel des catégories de fichier : recherche libre et bornes en base. */
@DataJpaTest
class CategorieFichierSpecificationTest {

    @Autowired
    private CategorieFichierRepository depot;

    @Autowired
    private TestEntityManager em;

    @BeforeEach
    void preparer() {
        categorie("Procedures", "Procedures qualite");
        categorie("Enregistrements", "Donnees de mesure");
        categorie("Plans", "Plans qualite");
        em.flush();
    }

    @Test
    @DisplayName("La recherche libre borne la sélection en base")
    void recherche() {
        Page<CategorieFichier> page = depot.findAll(CategorieFichierSpecification.de("qualite"),
                PageRequest.of(0, 20));

        assertThat(page.getContent()).extracting(CategorieFichier::getLibelleCategorie)
                .containsExactlyInAnyOrder("Procedures", "Plans");
    }

    @Test
    @DisplayName("Le tri et les bornes s'appliquent en base, avec le décompte du total")
    void pagination_et_tri() {
        Page<CategorieFichier> premiere = depot.findAll(CategorieFichierSpecification.de(null),
                PageRequest.of(0, 2, Sort.by(Sort.Direction.ASC, "libelleCategorie")));

        assertThat(premiere.getContent()).extracting(CategorieFichier::getLibelleCategorie)
                .containsExactly("Enregistrements", "Plans");
        assertThat(premiere.getTotalElements()).isEqualTo(3);
        assertThat(premiere.getTotalPages()).isEqualTo(2);
        assertThat(premiere.isLast()).isFalse();
    }

    private CategorieFichier categorie(String libelle, String description) {
        CategorieFichier categorie = new CategorieFichier();
        categorie.setLibelleCategorie(libelle);
        categorie.setDescriptionCategorie(description);
        return em.persist(categorie);
    }
}
