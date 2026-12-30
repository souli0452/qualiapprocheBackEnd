package com.qualiapproche.planification.repository;

import com.qualiapproche.planification.entities.Categorie;
import com.qualiapproche.planification.entities.Perimetre;
import com.qualiapproche.planification.enumeration.TypeCategorie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** La sélection paginée des périmètres d'analyse : direction, actifs, niveau, recherche libre. */
@DataJpaTest
class PerimetreSpecificationTest {

    private static final UUID DIRECTION = UUID.randomUUID();
    private static final UUID AUTRE_DIRECTION = UUID.randomUUID();

    @Autowired
    private PerimetreRepository depot;

    @Autowired
    private TestEntityManager em;

    private UUID sousCategorie;

    @BeforeEach
    void preparer() {
        Categorie parent = em.persist(categorie("Technologiques et informatiques", null));
        Categorie sous = categorie("Infrastructure", parent.getId());
        sousCategorie = em.persist(sous).getId();
        em.persist(categorie("Applications", parent.getId()));

        em.persist(perimetre("Cartographie opérationnelle 2026", sous.getId(), true, DIRECTION,
                "Tous les processus de réalisation", "Projets d'investissement"));
        em.persist(perimetre("Projet de migration SI", sous.getId(), false, DIRECTION, "Le périmètre du projet", null));
        em.persist(perimetre("Cartographie autre direction", sous.getId(), true, AUTRE_DIRECTION, null, null));
        em.flush();
    }

    @Test
    @DisplayName("La direction borne la sélection, le filtre actifs la restreint")
    void direction_et_actifs() {
        Page<Perimetre> page = depot.findAll(
                PerimetreSpecification.de(DIRECTION, null, null, null), PageRequest.of(0, 20));
        assertThat(page.getContent()).extracting(Perimetre::getLibelle)
                .containsExactlyInAnyOrder("Cartographie opérationnelle 2026", "Projet de migration SI");

        Page<Perimetre> actifs = depot.findAll(
                PerimetreSpecification.de(DIRECTION, true, null, null), PageRequest.of(0, 20));
        assertThat(actifs.getContent()).extracting(Perimetre::getLibelle)
                .containsExactly("Cartographie opérationnelle 2026");
    }

    @Test
    @DisplayName("Le niveau et la recherche libre restreignent la sélection en base")
    void niveau_et_recherche() {
        Page<Perimetre> parNiveau = depot.findAll(
                PerimetreSpecification.de(DIRECTION, null, sousCategorie, null), PageRequest.of(0, 20));
        assertThat(parNiveau.getTotalElements()).isEqualTo(2);

        Page<Perimetre> cherches = depot.findAll(
                PerimetreSpecification.de(DIRECTION, null, null, "investissement"), PageRequest.of(0, 20));
        assertThat(cherches.getContent()).extracting(Perimetre::getLibelle)
                .containsExactly("Cartographie opérationnelle 2026");

        Page<Perimetre> parInclusions = depot.findAll(
                PerimetreSpecification.de(DIRECTION, null, null, "projet"), PageRequest.of(0, 20));
        assertThat(parInclusions.getContent()).extracting(Perimetre::getLibelle)
                .containsExactlyInAnyOrder("Cartographie opérationnelle 2026", "Projet de migration SI");
    }

    @Test
    @DisplayName("Le tri et les bornes s'appliquent en base, avec le décompte du total")
    void pagination_et_tri() {
        Page<Perimetre> premiere = depot.findAll(
                PerimetreSpecification.de(DIRECTION, null, null, null),
                PageRequest.of(0, 1, Sort.by(Sort.Direction.ASC, "libelle")));
        assertThat(premiere.getContent()).extracting(Perimetre::getLibelle)
                .containsExactly("Cartographie opérationnelle 2026");
        assertThat(premiere.getTotalElements()).isEqualTo(2);
        assertThat(premiere.isLast()).isFalse();
    }

    private Categorie categorie(String libelle, UUID parentId) {
        Categorie categorie = new Categorie();
        categorie.setLibelle(libelle);
        categorie.setType(TypeCategorie.RISQUE);
        categorie.setParentId(parentId);
        categorie.setOrdre(1);
        return categorie;
    }

    private Perimetre perimetre(String libelle, UUID niveauId, boolean actif, UUID directionId,
                                String inclusions, String exclusions) {
        Perimetre perimetre = new Perimetre();
        perimetre.setLibelle(libelle);
        perimetre.setNiveau(em.find(Categorie.class, niveauId));
        perimetre.setActif(actif);
        perimetre.setDirectionId(directionId);
        perimetre.setInclusions(inclusions);
        perimetre.setExclusions(exclusions);
        return perimetre;
    }
}
