package com.qualiapproche.referentiel.repository;

import com.qualiapproche.referentiel.entities.Prestataire;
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

/** La sélection paginée du référentiel des prestataires : recherche libre et bornes en base. */
@DataJpaTest
class PrestataireSpecificationTest {

    @Autowired
    private PrestataireRepository depot;

    @Autowired
    private TestEntityManager em;

    @BeforeEach
    void preparer() {
        prestataire("Maintenance Pro", "support@maintenance.bf");
        prestataire("Cabinet Audit", "contact@cabinet.bf");
        prestataire("Info Services", "info@infoservices.bf");
        em.flush();
    }

    @Test
    @DisplayName("La recherche libre borne la sélection en base")
    void recherche() {
        Page<Prestataire> page = depot.findAll(PrestataireSpecification.de("audit"), PageRequest.of(0, 20));

        assertThat(page.getContent()).extracting(Prestataire::getNomPrestataire).containsExactly("Cabinet Audit");
    }

    @Test
    @DisplayName("Le tri et les bornes s'appliquent en base, avec le décompte du total")
    void pagination_et_tri() {
        Page<Prestataire> premiere = depot.findAll(PrestataireSpecification.de(null),
                PageRequest.of(0, 2, Sort.by(Sort.Direction.ASC, "nomPrestataire")));

        assertThat(premiere.getContent()).extracting(Prestataire::getNomPrestataire)
                .containsExactly("Cabinet Audit", "Info Services");
        assertThat(premiere.getTotalElements()).isEqualTo(3);
        assertThat(premiere.getTotalPages()).isEqualTo(2);
        assertThat(premiere.isLast()).isFalse();
    }

    private Prestataire prestataire(String nom, String email) {
        Prestataire prestataire = new Prestataire();
        prestataire.setNomPrestataire(nom);
        prestataire.setEmailPrestataire(email);
        return em.persist(prestataire);
    }
}
