package com.qualiapproche.referentiel.repository;

import com.qualiapproche.referentiel.entities.Exigence;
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

/** La sélection paginée du référentiel des exigences : recherche libre et bornes en base. */
@DataJpaTest
class ExigenceSpecificationTest {

    @Autowired
    private ExigenceRepository depot;

    @Autowired
    private TestEntityManager em;

    @BeforeEach
    void preparer() {
        exigence("Traçabilité", "Tracer les lots");
        exigence("Compétences", "Maintenir les compétences");
        exigence("Matériel étalonné", "Étalonnage des équipements");
        em.flush();
    }

    @Test
    @DisplayName("La recherche libre borne la sélection en base")
    void recherche() {
        Page<Exigence> page = depot.findAll(ExigenceSpecification.de("étalonnage"), PageRequest.of(0, 20));

        assertThat(page.getContent()).extracting(Exigence::getLibelleExigence).containsExactly("Matériel étalonné");
    }

    @Test
    @DisplayName("Le tri et les bornes s'appliquent en base, avec le décompte du total")
    void pagination_et_tri() {
        Page<Exigence> premiere = depot.findAll(ExigenceSpecification.de(null),
                PageRequest.of(0, 2, Sort.by(Sort.Direction.DESC, "libelleExigence")));

        assertThat(premiere.getContent()).extracting(Exigence::getLibelleExigence)
                .containsExactly("Traçabilité", "Matériel étalonné");
        assertThat(premiere.getTotalElements()).isEqualTo(3);
        assertThat(premiere.getTotalPages()).isEqualTo(2);
        assertThat(premiere.isLast()).isFalse();
    }

    private Exigence exigence(String libelle, String description) {
        Exigence exigence = new Exigence();
        exigence.setLibelleExigence(libelle);
        exigence.setDescriptionExigence(description);
        return em.persist(exigence);
    }
}
