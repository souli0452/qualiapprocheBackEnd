package com.qualiapproche.planification.repository;

import com.qualiapproche.planification.dto.FiltreRisques;
import com.qualiapproche.planification.entities.Categorie;
import com.qualiapproche.planification.entities.CelluleMatrice;
import com.qualiapproche.planification.entities.Perimetre;
import com.qualiapproche.planification.entities.ReglagesRisques;
import com.qualiapproche.planification.entities.Risque;
import com.qualiapproche.planification.enumeration.NiveauCriticite;
import com.qualiapproche.planification.enumeration.RegleCalcul;
import com.qualiapproche.planification.enumeration.StatutPerimetre;
import com.qualiapproche.planification.enumeration.StatutRisque;
import com.qualiapproche.planification.enumeration.TypeCategorie;
import com.qualiapproche.planification.enumeration.TypeCotation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** La sélection paginée du registre : les filtres se lisent en base, sans charger le registre entier. */
@DataJpaTest
class RisqueSpecificationTest {

    private static final UUID DIRECTION = UUID.randomUUID();
    private static final UUID AUTRE_DIRECTION = UUID.randomUUID();

    @Autowired
    private RisqueRepository depot;

    @Autowired
    private TestEntityManager em;

    private final ReglagesRisques seuils = ReglagesRisques.parDefaut();

    private UUID processus;
    private UUID categorie;
    private UUID sousCategorie;

    @BeforeEach
    void preparer() {
        processus = UUID.randomUUID();
        Categorie racine = categorie("Fournisseurs", null);
        Categorie enfant = categorie("Achats", racine.getId());
        categorie = racine.getId();
        sousCategorie = enfant.getId();

        Risque r001 = risque("R-2026-001", StatutRisque.EN_ANALYSE, racine.getId(), DIRECTION);
        Risque eleveSansActuelle = risque("R-2026-002", StatutRisque.EN_TRAITEMENT, enfant.getId(), DIRECTION);
        eleveSansActuelle.noter(TypeCotation.BRUTE, 3, 4, null, 12);
        Risque modereCourant = risque("R-2026-003", StatutRisque.EN_SUIVI, null, DIRECTION);
        modereCourant.noter(TypeCotation.BRUTE, 2, 5, null, 10);
        modereCourant.noter(TypeCotation.ACTUELLE, 2, 3, null, 6);
        Risque clos = risque("R-2026-004", StatutRisque.CLOS, null, DIRECTION);
        clos.setArchive(true);
        risque("R-2026-005", StatutRisque.EN_ANALYSE, null, AUTRE_DIRECTION);

        Perimetre perimetre = new Perimetre();
        perimetre.setReference("PER-2026-001");
        perimetre.setLibelle("Cartographie opérationnelle 2026");
        perimetre.setStatut(StatutPerimetre.ACTIF);
        perimetre.setDirectionId(DIRECTION);
        perimetre.setNiveau(em.find(Categorie.class, sousCategorie));
        em.persist(perimetre);
        r001.setPerimetre(perimetre);
        em.flush();
    }

    @Test
    @DisplayName("La direction borne la sélection ; les archivés ne s'y lisent qu'à demande expresse")
    void direction_et_archives() {
        Page<Risque> page = depot.findAll(
                RisqueSpecification.de(DIRECTION, FiltreRisques.aucun(), seuils), PageRequest.of(0, 20));

        assertThat(page.getContent()).extracting(Risque::getReference)
                .containsExactlyInAnyOrder("R-2026-001", "R-2026-002", "R-2026-003");

        Page<Risque> avecArchives = depot.findAll(RisqueSpecification.de(DIRECTION,
                new FiltreRisques(null, null, true, null, null, null, null, null, null, false, null), seuils),
                PageRequest.of(0, 20));
        assertThat(avecArchives.getContent()).extracting(Risque::getReference).contains("R-2026-004");
    }

    @Test
    @DisplayName("Le filtre « en cours » écarte clos et rejetés, même demandés parmi les archives")
    void en_cours() {
        Page<Risque> page = depot.findAll(RisqueSpecification.de(DIRECTION,
                new FiltreRisques(null, null, true, null, null, null, null, null, null, true, null), seuils),
                PageRequest.of(0, 20));

        assertThat(page.getContent()).extracting(Risque::getReference)
                .containsExactlyInAnyOrder("R-2026-001", "R-2026-002", "R-2026-003");
    }

    @Test
    @DisplayName("Filtrer sur une catégorie retient aussi les fiches classées dans ses sous-catégories")
    void categorie_et_sous_categories() {
        Page<Risque> page = depot.findAll(RisqueSpecification.de(DIRECTION,
                new FiltreRisques(null, null, false, categorie, null, null, null, null, null, false, null), seuils),
                PageRequest.of(0, 20));
        assertThat(page.getContent()).extracting(Risque::getReference)
                .containsExactlyInAnyOrder("R-2026-001", "R-2026-002");

        Page<Risque> sousSeule = depot.findAll(RisqueSpecification.de(DIRECTION,
                new FiltreRisques(null, null, false, sousCategorie, null, null, null, null, null, false, null), seuils),
                PageRequest.of(0, 20));
        assertThat(sousSeule.getContent()).extracting(Risque::getReference).containsExactly("R-2026-002");
    }

    @Test
    @DisplayName("Le niveau se lit sur la cotation courante : l'actuelle dès qu'elle est cotée, la brute sinon")
    void niveau_sur_la_cotation_courante() {
        Page<Risque> eleves = depot.findAll(RisqueSpecification.de(DIRECTION,
                new FiltreRisques(null, null, false, null, NiveauCriticite.ELEVE, null, null, null, null, false, null),
                seuils), PageRequest.of(0, 20));
        assertThat(eleves.getContent()).extracting(Risque::getReference).containsExactly("R-2026-002");

        Page<Risque> moderees = depot.findAll(RisqueSpecification.de(DIRECTION,
                new FiltreRisques(null, null, false, null, NiveauCriticite.MODERE, null, null, null, null, false, null),
                seuils), PageRequest.of(0, 20));
        assertThat(moderees.getContent()).extracting(Risque::getReference).containsExactly("R-2026-003");
    }

    @Test
    @DisplayName("Avec la matrice personnalisée, le niveau se lit sur les cases, pas sur les seuils")
    void niveau_par_la_matrice() {
        ReglagesRisques matrice = ReglagesRisques.parDefaut();
        matrice.setRegleCalcul(RegleCalcul.MATRICE_PERSONNALISEE);
        matrice.setCellules(List.of(new CelluleMatrice(3, 4, NiveauCriticite.CRITIQUE)));

        Page<Risque> critiques = depot.findAll(RisqueSpecification.de(DIRECTION,
                new FiltreRisques(null, null, false, null, NiveauCriticite.CRITIQUE, TypeCotation.BRUTE,
                        null, null, null, false, null), matrice), PageRequest.of(0, 20));
        assertThat(critiques.getContent()).extracting(Risque::getReference).containsExactly("R-2026-002");

        Page<Risque> eleves = depot.findAll(RisqueSpecification.de(DIRECTION,
                new FiltreRisques(null, null, false, null, NiveauCriticite.ELEVE, TypeCotation.BRUTE,
                        null, null, null, false, null), matrice), PageRequest.of(0, 20));
        assertThat(eleves.getContent()).isEmpty();
    }

    @Test
    @DisplayName("L'appétence compare le score au seuil accepté par la direction")
    void appetence() {
        Page<Risque> hors = depot.findAll(RisqueSpecification.de(DIRECTION,
                new FiltreRisques(null, null, false, null, null, TypeCotation.BRUTE, null, null, true, false, null),
                seuils), PageRequest.of(0, 20));
        assertThat(hors.getContent()).extracting(Risque::getReference)
                .containsExactlyInAnyOrder("R-2026-002", "R-2026-003");

        Page<Risque> dedans = depot.findAll(RisqueSpecification.de(DIRECTION,
                new FiltreRisques(null, null, false, null, null, TypeCotation.BRUTE, null, null, false, false, null),
                seuils), PageRequest.of(0, 20));
        assertThat(dedans.getContent()).isEmpty();
    }

    @Test
    @DisplayName("La case de la cartographie filtre probabilité et gravité de la vue choisie")
    void case_de_la_cartographie() {
        Page<Risque> page = depot.findAll(RisqueSpecification.de(DIRECTION,
                new FiltreRisques(null, null, false, null, null, TypeCotation.ACTUELLE, 2, 3, null, false, null),
                seuils), PageRequest.of(0, 20));
        assertThat(page.getContent()).extracting(Risque::getReference).containsExactly("R-2026-003");
    }

    @Test
    @DisplayName("Le tri et les bornes s'appliquent en base, avec le décompte du total")
    void pagination_et_tri() {
        Page<Risque> premiere = depot.findAll(
                RisqueSpecification.de(DIRECTION, FiltreRisques.aucun(), seuils),
                PageRequest.of(0, 2, org.springframework.data.domain.Sort.by(
                        org.springframework.data.domain.Sort.Direction.DESC, "reference")));

        assertThat(premiere.getContent()).extracting(Risque::getReference)
                .containsExactly("R-2026-003", "R-2026-002");
        assertThat(premiere.getTotalElements()).isEqualTo(3);
        assertThat(premiere.getTotalPages()).isEqualTo(2);
        assertThat(premiere.isLast()).isFalse();
    }

    @Test
    @DisplayName("Le filtre par périmètre ne retient que les risques rattachés, en base")
    void perimetre() {
        Page<Risque> tous = depot.findAll(
                RisqueSpecification.de(DIRECTION, FiltreRisques.aucun(), seuils), PageRequest.of(0, 20));
        UUID perimetreId = tous.getContent().stream().filter(r -> r.getPerimetre() != null)
                .map(r -> r.getPerimetre().getId()).findFirst().orElseThrow();

        Page<Risque> filtres = depot.findAll(RisqueSpecification.de(DIRECTION,
                new FiltreRisques(null, null, true, null, null, null, null, null, null, false, perimetreId),
                seuils), PageRequest.of(0, 20));

        assertThat(filtres.getContent()).extracting(Risque::getReference).containsExactly("R-2026-001");
    }

    private Categorie categorie(String libelle, UUID parentId) {
        Categorie c = new Categorie();
        c.setLibelle(libelle);
        c.setType(TypeCategorie.LES_DEUX);
        c.setParentId(parentId);
        c.setDirectionId(DIRECTION);
        return em.persist(c);
    }

    private Risque risque(String reference, StatutRisque statut, UUID categorieId, UUID directionId) {
        Risque r = new Risque();
        r.setReference(reference);
        r.setIntitule("Risque " + reference);
        r.setProcessusId(processus);
        r.setStatut(statut);
        r.setCategorieId(categorieId);
        r.setDirectionId(directionId);
        return em.persist(r);
    }
}
