package com.qualiapproche.planification.repository;

import com.qualiapproche.planification.entities.Categorie;
import com.qualiapproche.planification.entities.Perimetre;
import com.qualiapproche.planification.enumeration.StatutPerimetre;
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

/** La sélection paginée des périmètres d'analyse : direction, statut, niveau, recherche libre. */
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

        em.persist(perimetre("PER-2026-001", "Cartographie opérationnelle 2026", sous.getId(),
                StatutPerimetre.ACTIF, DIRECTION, "Tous les processus de réalisation", "Projets d'investissement"));
        em.persist(perimetre("PER-2026-002", "Projet de migration SI", sous.getId(),
                StatutPerimetre.CLOS, DIRECTION, "Le périmètre du projet", null));
        em.persist(perimetre("PER-2026-003", "Cartographie en préparation", sous.getId(),
                StatutPerimetre.EN_PREPARATION, DIRECTION, null, null));
        em.persist(perimetre("PER-2026-004", "Cartographie autre direction", sous.getId(),
                StatutPerimetre.ACTIF, AUTRE_DIRECTION, null, null));
        em.flush();
    }

    @Test
    @DisplayName("La direction borne la sélection, le statut la restreint")
    void direction_et_statut() {
        Page<Perimetre> page = depot.findAll(
                PerimetreSpecification.de(DIRECTION, null, null, null), PageRequest.of(0, 20));
        assertThat(page.getContent()).extracting(Perimetre::getLibelle)
                .containsExactlyInAnyOrder("Cartographie opérationnelle 2026", "Projet de migration SI",
                        "Cartographie en préparation");

        Page<Perimetre> actifs = depot.findAll(
                PerimetreSpecification.de(DIRECTION, StatutPerimetre.ACTIF, null, null), PageRequest.of(0, 20));
        assertThat(actifs.getContent()).extracting(Perimetre::getLibelle)
                .containsExactly("Cartographie opérationnelle 2026");
    }

    @Test
    @DisplayName("Le niveau et la recherche libre restreignent la sélection en base")
    void niveau_et_recherche() {
        Page<Perimetre> parNiveau = depot.findAll(
                PerimetreSpecification.de(DIRECTION, null, sousCategorie, null), PageRequest.of(0, 20));
        assertThat(parNiveau.getTotalElements()).isEqualTo(3);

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
                PageRequest.of(0, 2, Sort.by(Sort.Direction.ASC, "reference")));
        assertThat(premiere.getContent()).extracting(Perimetre::getReference)
                .containsExactly("PER-2026-001", "PER-2026-002");
        assertThat(premiere.getTotalElements()).isEqualTo(3);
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

    private Perimetre perimetre(String reference, String libelle, UUID niveauId, StatutPerimetre statut,
                                UUID directionId, String inclusions, String exclusions) {
        Perimetre perimetre = new Perimetre();
        perimetre.setReference(reference);
        perimetre.setLibelle(libelle);
        perimetre.setNiveau(em.find(Categorie.class, niveauId));
        perimetre.setStatut(statut);
        perimetre.setDirectionId(directionId);
        perimetre.setInclusions(inclusions);
        perimetre.setExclusions(exclusions);
        return perimetre;
    }
}
