package com.qualiapproche.planification.service;

import com.qualiapproche.planification.dto.CartographieDto;
import com.qualiapproche.planification.dto.FiltreRisques;
import com.qualiapproche.planification.dto.TableauDeBordRisquesDto;
import com.qualiapproche.planification.entities.MoyenMaitrise;
import com.qualiapproche.planification.entities.ReglagesRisques;
import com.qualiapproche.planification.entities.Risque;
import com.qualiapproche.planification.enumeration.NiveauCriticite;
import com.qualiapproche.planification.enumeration.OptionTraitement;
import com.qualiapproche.planification.enumeration.StatutRisque;
import com.qualiapproche.planification.enumeration.TypeCotation;
import com.qualiapproche.planification.enumeration.TypeMoyenMaitrise;
import com.qualiapproche.planification.enumeration.TypeRapport;
import com.qualiapproche.storage.ModeleDeDocument;
import com.qualiapproche.storage.RenduDocument;
import com.qualiapproche.storage.RenduTableur;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** Cartographie, filtres et rapports : les mêmes filtres donnent les mêmes risques partout. */
class RestitutionTest {

    private static final UUID ACHATS = UUID.randomUUID();
    private static final UUID SI = UUID.randomUUID();
    private static final UUID FOURNISSEURS = UUID.randomUUID();
    private static final UUID SOUS_TRAITANCE = UUID.randomUUID();
    private final ReglagesRisques reglages = ReglagesRisques.parDefaut();

    private static Risque risque(String reference, UUID processus, StatutRisque statut, int p, int g, Integer pc, Integer gc) {
        Risque r = Risque.builder().reference(reference).intitule("Risque " + reference).processusId(processus)
                .processusLibelle(processus == ACHATS ? "Achats" : "Systèmes d'information").categorie("Fournisseurs")
                .categorieId(FOURNISSEURS)
                .statut(statut).optionTraitement(OptionTraitement.REDUIRE).build();
        r.setId(UUID.randomUUID());
        r.noter(TypeCotation.BRUTE, p, g, null, p * g);
        if (pc != null) {
            r.noter(TypeCotation.ACTUELLE, pc, gc, null, pc * gc);
        }
        return r;
    }

    private final Risque critique = risque("R-1", ACHATS, StatutRisque.EN_TRAITEMENT, 5, 5, 4, 4);
    private final Risque modere = risque("R-2", SI, StatutRisque.SOUS_SURVEILLANCE, 4, 4, 2, 3);
    private final Risque clos = risque("R-3", SI, StatutRisque.CLOS, 5, 5, 1, 1);
    private final Risque brut = risque("R-4", ACHATS, StatutRisque.EN_ANALYSE, 2, 5, null, null);

    @Test
    @DisplayName("Les filtres retiennent par case, niveau, appétence et vue ; la vue courante est l'actuelle, sinon la brute")
    void filtres() {
        FiltreRisques caseCritique = new FiltreRisques(null, null, false, null, null, null, 4, 4, null, false, null);
        assertThat(caseCritique.retient(critique, reglages)).isTrue();
        assertThat(caseCritique.retient(modere, reglages)).isFalse();

        FiltreRisques critiquesBruts = new FiltreRisques(null, null, false, null, NiveauCriticite.CRITIQUE, TypeCotation.BRUTE,
                null, null, null, true, null);
        // R-2 est modéré aujourd'hui, mais critique avant ses moyens de maîtrise : la vue brute le retient.
        assertThat(critiquesBruts.retient(modere, reglages)).isTrue();
        assertThat(new FiltreRisques(null, null, false, null, NiveauCriticite.CRITIQUE, null, null, null, null, true, null)
                .retient(modere, reglages)).isFalse();
        assertThat(critiquesBruts.retient(critique, reglages)).isTrue();
        assertThat(critiquesBruts.retient(clos, reglages)).isFalse();

        FiltreRisques hors = new FiltreRisques(null, null, false, FOURNISSEURS, null, null, null, null, true, false, null);
        assertThat(hors.retient(brut, reglages)).isTrue();
        assertThat(hors.retient(modere, reglages)).isFalse();
        assertThat(hors.enClair("Fournisseurs")).contains("Catégorie : Fournisseurs").contains("hors appétence");

        // Une catégorie filtrée retient ses sous-catégories, et seulement elles.
        brut.setCategorieId(SOUS_TRAITANCE);
        FiltreRisques parCategorie = new FiltreRisques(null, null, false, FOURNISSEURS, null, null, null, null, null, false, null);
        assertThat(parCategorie.retient(brut, reglages, java.util.Set.of(FOURNISSEURS, SOUS_TRAITANCE))).isTrue();
        assertThat(parCategorie.retient(brut, reglages)).isFalse();
        brut.setCategorieId(null);
        assertThat(parCategorie.retient(brut, reglages, java.util.Set.of(FOURNISSEURS))).isFalse();
    }

    @Test
    @DisplayName("La cartographie place chaque risque dans sa case, compte par processus et totalise la matrice")
    void cartographie() {
        CartographieDto carte = CartographieService.composer(List.of(critique, modere, brut),
                FiltreRisques.aucun().enCoursSeulement(), reglages, "");

        assertThat(carte.cases()).hasSize(25);
        assertThat(carte.total()).isEqualTo(3);
        CartographieDto.CaseDto quatreQuatre = carte.cases().stream()
                .filter(c -> c.probabilite() == 4 && c.gravite() == 4).findFirst().orElseThrow();
        assertThat(quatreQuatre.nombre()).isEqualTo(1);
        assertThat(quatreQuatre.niveau().code()).isEqualTo("CRITIQUE");
        assertThat(quatreQuatre.risques().get(0).reference()).isEqualTo("R-1");
        assertThat(carte.cases().get(0).gravite()).isEqualTo(5);
        CartographieDto.ProcessusDto achats = carte.parProcessus().stream()
                .filter(p -> p.processusId().equals(ACHATS)).findFirst().orElseThrow();
        assertThat(achats.total()).isEqualTo(2);
        assertThat(achats.parNiveau()).containsEntry("CRITIQUE", 1).containsEntry("ELEVE", 1);
        assertThat(carte.probabilites().get(4).libelle()).isEqualTo("Quasi certain");
    }

    private DocumentsDesRisques.Contenu contenu(TypeRapport rapport, List<Risque> risques) {
        FiltreRisques filtre = FiltreRisques.aucun();
        CartographieDto carte = CartographieService.composer(risques, filtre.enCoursSeulement(), reglages, "");
        TableauDeBordRisquesDto synthese = new TableauDeBordRisquesDto("", risques.size(),
                Map.of("FAIBLE", 0, "MODERE", 1, "ELEVE", 1, "CRITIQUE", 1, "NON_COTE", 0), Map.of(), Map.of(), 2, 0, 0, 0, 0, 1,
                4, 1, 25, 0, 1, Map.of(), 0, 0, List.of(), carte);
        MoyenMaitrise moyen = MoyenMaitrise.builder().risqueId(critique.getId()).intitule("Double validation")
                .type(TypeMoyenMaitrise.PREVENTION).build();
        return new DocumentsDesRisques.Contenu(rapport, filtre, reglages, risques, Map.of(critique.getId(), List.of(moyen)),
                List.of(), synthese, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 21), LocalDate.of(2026, 12, 21),
                "Awa Traoré", new ModeleDeDocument.EnTete("Direction de la qualité", null, null, null, null),
                "Catégorie : Fournisseurs");
    }

    @Test
    @DisplayName("Le registre exporté a exactement les lignes du registre filtré, et son en-tête dit organisation, date, auteur, filtres")
    void registre() {
        ModeleDeDocument document = DocumentsDesRisques.composer(contenu(TypeRapport.REGISTRE_RISQUES,
                List.of(critique, modere, brut)));

        assertThat(document.sections().get(0).paragraphes())
                .anyMatch(p -> p.contains("Direction de la qualité"))
                .anyMatch(p -> p.contains("21/12/2026") && p.contains("Awa Traoré"))
                .anyMatch(p -> p.equals("Filtres : Catégorie : Fournisseurs"));
        assertThat(document.sections().get(1).tableau().lignes()).hasSize(3);
        assertThat(document.sections().get(1).tableau().lignes().get(0).get(0)).isEqualTo("R-1");

        ModeleDeDocument vide = DocumentsDesRisques.composer(contenu(TypeRapport.REGISTRE_RISQUES, List.of()));
        assertThat(vide.sections().get(1).paragraphes().get(0)).contains("registre exporté est vide");
    }

    @Test
    @DisplayName("Chaque rapport se compose et se rend en PDF, en Word et en Excel")
    void tous_les_rapports_se_rendent() {
        RenduDocument rendu = new RenduDocument();
        for (TypeRapport rapport : TypeRapport.values()) {
            ModeleDeDocument document = DocumentsDesRisques.composer(contenu(rapport, List.of(critique, modere, clos, brut)));
            assertThat(rendu.rendre(document, RenduDocument.Format.PDF)).as(rapport.name()).isNotEmpty();
            assertThat(rendu.rendre(document, RenduDocument.Format.WORD)).as(rapport.name()).isNotEmpty();
            assertThat(RenduTableur.rendre(document)).as(rapport.name()).isNotEmpty();
        }
    }

    @Test
    @DisplayName("Le rapport de revue de direction couvre synthèse, arbitrages, évolution, efficacité et opportunités (US-42)")
    void revue_de_direction() {
        ModeleDeDocument document = DocumentsDesRisques.composer(contenu(TypeRapport.REVUE_DIRECTION,
                List.of(critique, modere, clos, brut)));
        List<String> titres = document.sections().stream().map(ModeleDeDocument.Section::titre).toList();
        assertThat(titres).anyMatch(t -> t.startsWith("1. Synthèse")).anyMatch(t -> t.startsWith("2. Risques à arbitrer"))
                .anyMatch(t -> t.startsWith("3. Évolution")).anyMatch(t -> t.startsWith("4. Efficacité"))
                .anyMatch(t -> t.startsWith("5. Opportunités"));
        ModeleDeDocument.Section arbitrer = document.sections().stream()
                .filter(s -> s.titre().startsWith("2.")).findFirst().orElseThrow();
        assertThat(arbitrer.tableau().lignes()).extracting(l -> l.get(0)).containsExactlyInAnyOrder("R-1", "R-4");
        assertThat(DocumentsDesRisques.nomDuFichier(TypeRapport.REVUE_DIRECTION, LocalDate.of(2026, 12, 21), "pdf"))
                .isEqualTo("Rapport-pour-la-revue-de-direction_2026-12-21.pdf");
    }
}
