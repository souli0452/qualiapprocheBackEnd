package com.qualiapproche.referentiel.repository;

import com.qualiapproche.referentiel.entities.Reglementation;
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

/** La sélection paginée du référentiel des réglementations : recherche libre et bornes en base. */
@DataJpaTest
class ReglementationSpecificationTest {

    @Autowired
    private ReglementationRepository depot;

    @Autowired
    private TestEntityManager em;

    @BeforeEach
    void preparer() {
        reglementation("ISO 9001", "Organisme accrediteur", "Systeme qualite");
        reglementation("ISO 14001", "Organisme environnement", "Environnement");
        reglementation("OHSAS 18001", "Organisme sante", "Sante et securite");
        em.flush();
    }

    @Test
    @DisplayName("La recherche libre borne la sélection en base")
    void recherche() {
        Page<Reglementation> page = depot.findAll(ReglementationSpecification.de("securite"),
                PageRequest.of(0, 20));

        assertThat(page.getContent()).extracting(Reglementation::getNomReglementation).containsExactly("OHSAS 18001");
    }

    @Test
    @DisplayName("Le tri et les bornes s'appliquent en base, avec le décompte du total")
    void pagination_et_tri() {
        Page<Reglementation> premiere = depot.findAll(ReglementationSpecification.de(null),
                PageRequest.of(0, 2, Sort.by(Sort.Direction.DESC, "nomReglementation")));

        assertThat(premiere.getContent()).extracting(Reglementation::getNomReglementation)
                .containsExactly("OHSAS 18001", "ISO 9001");
        assertThat(premiere.getTotalElements()).isEqualTo(3);
        assertThat(premiere.getTotalPages()).isEqualTo(2);
        assertThat(premiere.isLast()).isFalse();
    }

    private Reglementation reglementation(String nom, String organisme, String description) {
        Reglementation reglementation = new Reglementation();
        reglementation.setNomReglementation(nom);
        reglementation.setOrganismeReglementation(organisme);
        reglementation.setDescriptionReglementation(description);
        return em.persist(reglementation);
    }
}
