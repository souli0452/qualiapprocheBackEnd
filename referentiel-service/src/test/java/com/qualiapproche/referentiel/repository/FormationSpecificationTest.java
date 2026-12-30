package com.qualiapproche.referentiel.repository;

import com.qualiapproche.common.utils.StatutEnum;
import com.qualiapproche.referentiel.entities.Formation;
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

/** La sélection paginée du référentiel des formations : recherche libre et bornes en base. */
@DataJpaTest
class FormationSpecificationTest {

    @Autowired
    private FormationRepository depot;

    @Autowired
    private TestEntityManager em;

    @BeforeEach
    void preparer() {
        formation("Qualite interne", "Principes et pratiques");
        formation("Hygiene securite", "Regles de securite");
        formation("Gestion documentaire", "Cycle documentaire");
        em.flush();
    }

    @Test
    @DisplayName("La recherche libre borne la sélection en base")
    void recherche() {
        Page<Formation> page = depot.findAll(FormationSpecification.de("securite"), PageRequest.of(0, 20));

        assertThat(page.getContent()).extracting(Formation::getLibelleFormation).containsExactly("Hygiene securite");
    }

    @Test
    @DisplayName("Le tri et les bornes s'appliquent en base, avec le décompte du total")
    void pagination_et_tri() {
        Page<Formation> premiere = depot.findAll(FormationSpecification.de(null),
                PageRequest.of(0, 2, Sort.by(Sort.Direction.ASC, "libelleFormation")));

        assertThat(premiere.getContent()).extracting(Formation::getLibelleFormation)
                .containsExactly("Gestion documentaire", "Hygiene securite");
        assertThat(premiere.getTotalElements()).isEqualTo(3);
        assertThat(premiere.getTotalPages()).isEqualTo(2);
        assertThat(premiere.isLast()).isFalse();
    }

    private Formation formation(String libelle, String description) {
        Formation formation = new Formation();
        formation.setLibelleFormation(libelle);
        formation.setDescriptionFormation(description);
        formation.setStatut(StatutEnum.ACTIF);
        return em.persist(formation);
    }
}
