package com.qualiapproche.referentiel.repository;

import com.qualiapproche.referentiel.entities.Departement;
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

/** La sélection paginée du référentiel des départements : recherche libre et bornes en base. */
@DataJpaTest
class DepartementSpecificationTest {

    @Autowired
    private DepartementRepository depot;

    @Autowired
    private TestEntityManager em;

    @BeforeEach
    void preparer() {
        departement("Qualite", "Pilotage de la qualite");
        departement("RH", "Ressources humaines");
        departement("Production", "Ateliers");
        em.flush();
    }

    @Test
    @DisplayName("La recherche libre borne la sélection en base")
    void recherche() {
        Page<Departement> page = depot.findAll(DepartementSpecification.de("qual"), PageRequest.of(0, 20));

        assertThat(page.getContent()).extracting(Departement::getLibelleDepartement).containsExactly("Qualite");
    }

    @Test
    @DisplayName("Le tri et les bornes s'appliquent en base, avec le décompte du total")
    void pagination_et_tri() {
        Page<Departement> premiere = depot.findAll(DepartementSpecification.de(null),
                PageRequest.of(0, 2, Sort.by(Sort.Direction.DESC, "libelleDepartement")));

        assertThat(premiere.getContent()).extracting(Departement::getLibelleDepartement)
                .containsExactly("RH", "Qualite");
        assertThat(premiere.getTotalElements()).isEqualTo(3);
        assertThat(premiere.getTotalPages()).isEqualTo(2);
        assertThat(premiere.isLast()).isFalse();
    }

    private Departement departement(String libelle, String description) {
        Departement departement = new Departement();
        departement.setLibelleDepartement(libelle);
        departement.setDescriptionDepartement(description);
        return em.persist(departement);
    }
}
