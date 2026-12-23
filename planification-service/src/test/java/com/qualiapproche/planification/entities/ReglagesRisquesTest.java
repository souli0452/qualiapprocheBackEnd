package com.qualiapproche.planification.entities;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.planification.dto.Evaluation;
import com.qualiapproche.planification.dto.ReglagesRisquesDto;
import com.qualiapproche.planification.enumeration.Acceptabilite;
import com.qualiapproche.planification.enumeration.AxeEchelle;
import com.qualiapproche.planification.enumeration.Fonctionnalite;
import com.qualiapproche.planification.enumeration.MethodeAnalyse;
import com.qualiapproche.planification.enumeration.NiveauCriticite;
import com.qualiapproche.planification.enumeration.RegleCalcul;
import com.qualiapproche.planification.service.ParametrageParDefaut;
import com.qualiapproche.planification.service.ReglagesRisquesService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Les réglages livrés : une matrice 5 × 5 où Élevé et Critique sortent de l'appétence (réponse n° 6). */
class ReglagesRisquesTest {

    private final ReglagesRisques livres = ReglagesRisques.parDefaut();

    @Test
    @DisplayName("Le niveau se lit sur les seuils : 1–4 Faible, 5–9 Modéré, 10–14 Élevé, 15–25 Critique")
    void niveaux() {
        assertThat(livres.niveau(4)).isEqualTo(NiveauCriticite.FAIBLE);
        assertThat(livres.niveau(5)).isEqualTo(NiveauCriticite.MODERE);
        assertThat(livres.niveau(9)).isEqualTo(NiveauCriticite.MODERE);
        assertThat(livres.niveau(10)).isEqualTo(NiveauCriticite.ELEVE);
        assertThat(livres.niveau(15)).isEqualTo(NiveauCriticite.CRITIQUE);
        assertThat(livres.niveau(25)).isEqualTo(NiveauCriticite.CRITIQUE);
    }

    @Test
    @DisplayName("Par défaut, exactement les niveaux Élevé et Critique dépassent l'appétence")
    void appetence() {
        for (int score = 1; score <= 25; score++) {
            NiveauCriticite niveau = livres.niveau(score);
            boolean attendu = niveau == NiveauCriticite.ELEVE || niveau == NiveauCriticite.CRITIQUE;
            assertThat(livres.horsAppetence(score)).as("score %d", score).isEqualTo(attendu);
        }
    }

    @Test
    @DisplayName("Le délai de traitement dépend du niveau ; un risque faible n'a pas d'échéance automatique")
    void delais_de_traitement() {
        assertThat(livres.delaiTraitementJours(NiveauCriticite.CRITIQUE)).isEqualTo(30);
        assertThat(livres.delaiTraitementJours(NiveauCriticite.ELEVE)).isEqualTo(60);
        assertThat(livres.delaiTraitementJours(NiveauCriticite.MODERE)).isEqualTo(90);
        assertThat(livres.delaiTraitementJours(NiveauCriticite.FAIBLE)).isNull();
    }

    @Test
    @DisplayName("Les réglages livrés passent leur propre contrôle")
    void livres_valides() {
        ReglagesRisquesService.verifier(ReglagesRisquesDto.de(livres));
    }

    /** Les réglages livrés, avec d'autres échelles, règle et seuils. */
    private static ReglagesRisquesDto saisie(int p, int g, RegleCalcul regle, int modere, int eleve, int critique) {
        ReglagesRisquesDto d = ReglagesRisquesDto.de(ReglagesRisques.parDefaut());
        return new ReglagesRisquesDto(d.niveauMaturite(), p, g, regle, modere, eleve, critique, 9, d.niveauAppetence(),
                true, 30, 60, 90, 3, 6, 12, 12, null, null, null, null, null, null, null);
    }

    @Test
    @DisplayName("Des seuils qui ne croissent pas, ou qui sortent de la matrice, sont refusés ; l'échelle a une taille proposée")
    void seuils_refuses() {
        ReglagesRisquesDto inverses = saisie(5, 5, RegleCalcul.PRODUIT, 10, 5, 15);
        ReglagesRisquesDto horsMatrice = saisie(4, 4, RegleCalcul.PRODUIT, 5, 10, 20);
        ReglagesRisquesDto echelle = saisie(7, 5, RegleCalcul.PRODUIT, 5, 10, 15);
        ReglagesRisquesDto somme = saisie(5, 5, RegleCalcul.SOMME, 5, 10, 15);

        assertThatThrownBy(() -> ReglagesRisquesService.verifier(inverses)).isInstanceOf(BusinessException.class)
                .hasMessageContaining("croissants");
        assertThatThrownBy(() -> ReglagesRisquesService.verifier(horsMatrice)).isInstanceOf(BusinessException.class)
                .hasMessageContaining("16");
        assertThatThrownBy(() -> ReglagesRisquesService.verifier(echelle)).isInstanceOf(BusinessException.class)
                .hasMessageContaining("3, 4, 5, 6 ou 10");
        assertThatThrownBy(() -> ReglagesRisquesService.verifier(somme)).isInstanceOf(BusinessException.class)
                .hasMessageContaining("entre 2 et 10");
        ReglagesRisquesService.verifier(saisie(4, 5, RegleCalcul.PRODUIT, 4, 8, 12));
    }

    @Test
    @DisplayName("Les quatre règles de calcul : P × G, P × G × (1 − maîtrise), P + G, et la case de la matrice")
    void regles_de_calcul() {
        ReglagesRisques r = ReglagesRisques.parDefaut();
        assertThat(r.evaluer(3, 4, 3).score()).isEqualTo(12);

        r.setRegleCalcul(RegleCalcul.PRODUIT_MAITRISE);
        assertThat(r.evaluer(3, 4, 3).score()).isEqualTo(6);
        assertThat(r.evaluer(3, 4, null).score()).isEqualTo(12);
        assertThat(r.evaluer(4, 5, 4).score()).isEqualTo(5);

        r.setRegleCalcul(RegleCalcul.SOMME);
        assertThat(r.evaluer(3, 4, null).score()).isEqualTo(7);
        assertThat(r.scoreMax()).isEqualTo(10);

        r.setRegleCalcul(RegleCalcul.MATRICE_PERSONNALISEE);
        r.getCellules().addAll(ParametrageParDefaut.matriceDesSeuils(r));
        r.getCellules().removeIf(c -> c.getProbabilite() == 1 && c.getGravite() == 5);
        r.getCellules().add(new CelluleMatrice(1, 5, NiveauCriticite.CRITIQUE));
        Evaluation coin = r.evaluer(1, 5, null);
        assertThat(coin.niveau()).isEqualTo(NiveauCriticite.CRITIQUE);
        assertThat(coin.score()).isEqualTo(5);
        assertThat(coin.horsAppetence()).isTrue();
        assertThat(r.evaluer(2, 4, null).niveau()).isEqualTo(NiveauCriticite.MODERE);
        assertThat(r.evaluer(2, 4, null).horsAppetence()).isFalse();
    }

    @Test
    @DisplayName("Deux évaluations se comparent par niveau puis par score")
    void comparaison() {
        Evaluation moderee = new Evaluation(9, NiveauCriticite.MODERE, false);
        Evaluation critique = new Evaluation(5, NiveauCriticite.CRITIQUE, true);
        assertThat(moderee.auPlus(critique)).isTrue();
        assertThat(critique.auPlus(moderee)).isFalse();
        assertThat(new Evaluation(8, NiveauCriticite.MODERE, false).auPlus(moderee)).isTrue();
    }

    @Test
    @DisplayName("Le niveau de maturité active les fonctions de son niveau ; un interrupteur s'en écarte ; le registre reste actif")
    void maturite() {
        ReglagesRisques r = ReglagesRisques.parDefaut();
        r.setNiveauMaturite(1);
        assertThat(r.active(Fonctionnalite.OPPORTUNITES)).isFalse();
        assertThat(r.active(Fonctionnalite.CONTEXTE)).isFalse();
        assertThat(r.active(Fonctionnalite.PLAN_TRAITEMENT)).isFalse();
        assertThat(r.active(Fonctionnalite.SURVEILLANCE)).isFalse();
        assertThat(r.active(Fonctionnalite.VALIDATIONS)).isFalse();
        assertThat(r.active(Fonctionnalite.REGISTRE)).isTrue();
        assertThat(r.active(Fonctionnalite.CARTOGRAPHIE)).isTrue();

        r.getFonctionnalites().put(Fonctionnalite.KRI, true);
        assertThat(r.active(Fonctionnalite.KRI)).isTrue();
        r.getFonctionnalites().put(Fonctionnalite.REGISTRE, false);
        assertThat(r.active(Fonctionnalite.REGISTRE)).isTrue();

        r.setNiveauMaturite(3);
        assertThat(r.active(Fonctionnalite.OPPORTUNITES)).isTrue();
        assertThat(r.active(MethodeAnalyse.NOEUD_PAPILLON)).isTrue();
        assertThat(r.active(MethodeAnalyse.AMDEC)).isFalse();
        assertThat(r.active(MethodeAnalyse.PROBABILITE_GRAVITE)).isTrue();
    }

    @Test
    @DisplayName("Un interrupteur verrouillé ne se coupe pas ; un code inconnu est refusé")
    void interrupteurs() {
        ReglagesRisquesDto d = ReglagesRisquesDto.de(ReglagesRisques.parDefaut());
        List<ReglagesRisquesDto.InterrupteurDto> sansRegistre = d.fonctionnalites().stream()
                .map(f -> f.code().equals("REGISTRE") ? new ReglagesRisquesDto.InterrupteurDto(f.code(), f.libelle(),
                        f.niveauMin(), true, false) : f).toList();
        assertThatThrownBy(() -> ReglagesRisquesService.verifier(avec(d, sansRegistre, d.methodes())))
                .isInstanceOf(BusinessException.class).hasMessageContaining("ne se désactive pas");
        List<ReglagesRisquesDto.InterrupteurDto> inconnue = List.of(
                new ReglagesRisquesDto.InterrupteurDto("TELEPATHIE", "", 1, false, true));
        assertThatThrownBy(() -> ReglagesRisquesService.verifier(avec(d, inconnue, d.methodes())))
                .isInstanceOf(BusinessException.class).hasMessageContaining("n'existe pas");
        List<ReglagesRisquesDto.InterrupteurDto> sansPxG = List.of(
                new ReglagesRisquesDto.InterrupteurDto("PROBABILITE_GRAVITE", "", 1, true, false));
        assertThatThrownBy(() -> ReglagesRisquesService.verifier(avec(d, d.fonctionnalites(), sansPxG)))
                .isInstanceOf(BusinessException.class);
    }

    private static ReglagesRisquesDto avec(ReglagesRisquesDto d, List<ReglagesRisquesDto.InterrupteurDto> fonctions,
                                           List<ReglagesRisquesDto.InterrupteurDto> methodes) {
        return new ReglagesRisquesDto(d.niveauMaturite(), d.echelleProbabilite(), d.echelleGravite(), d.regleCalcul(),
                d.seuilModere(), d.seuilEleve(), d.seuilCritique(), d.seuilAppetence(), d.niveauAppetence(),
                d.arbitrageDirection(), 30, 60, 90, 3, 6, 12, 12, d.niveauxEchelle(), d.niveauxMaitrise(), d.matrice(),
                d.reglesDeNiveau(), fonctions, methodes, null);
    }

    @Test
    @DisplayName("Un libellé vide, un niveau oublié, une matrice incomplète sont refusés")
    void libelles_et_matrice() {
        ReglagesRisquesDto d = ReglagesRisquesDto.de(ReglagesRisques.parDefaut());
        List<ReglagesRisquesDto.NiveauEchelleDto> videAuTrois = d.niveauxEchelle().stream()
                .map(n -> n.axe() == AxeEchelle.PROBABILITE && n.rang() == 3
                        ? new ReglagesRisquesDto.NiveauEchelleDto(n.axe(), 3, "  ", null) : n).toList();
        assertThatThrownBy(() -> ReglagesRisquesService.verifier(new ReglagesRisquesDto(3, 5, 5, RegleCalcul.PRODUIT,
                5, 10, 15, 9, null, true, 30, 60, 90, 3, 6, 12, 12, videAuTrois, null, null, null, null, null, null)))
                .isInstanceOf(BusinessException.class).hasMessageContaining("libellé");
        List<ReglagesRisquesDto.NiveauEchelleDto> quatreSurCinq = d.niveauxEchelle().stream()
                .filter(n -> !(n.axe() == AxeEchelle.GRAVITE && n.rang() == 5)).toList();
        assertThatThrownBy(() -> ReglagesRisquesService.verifier(new ReglagesRisquesDto(3, 5, 5, RegleCalcul.PRODUIT,
                5, 10, 15, 9, null, true, 30, 60, 90, 3, 6, 12, 12, quatreSurCinq, null, null, null, null, null, null)))
                .isInstanceOf(BusinessException.class).hasMessageContaining("5 niveaux");
        List<ReglagesRisquesDto.CelluleDto> incomplete = d.matrice().subList(0, 24);
        assertThatThrownBy(() -> ReglagesRisquesService.verifier(new ReglagesRisquesDto(3, 5, 5,
                RegleCalcul.MATRICE_PERSONNALISEE, 5, 10, 15, 9, NiveauCriticite.MODERE, true, 30, 60, 90, 3, 6, 12, 12,
                null, null, incomplete, null, null, null, null)))
                .isInstanceOf(BusinessException.class).hasMessageContaining("25 cases");
    }

    @Test
    @DisplayName("Un rang se projette d'une échelle sur l'autre en gardant sa place ; un coefficient est ramené dans [0 ; 1]")
    void projection_et_coefficient() {
        assertThat(ParametrageParDefaut.projeter(1, 5, 3)).isEqualTo(1);
        assertThat(ParametrageParDefaut.projeter(3, 5, 3)).isEqualTo(2);
        assertThat(ParametrageParDefaut.projeter(4, 5, 3)).isEqualTo(3);
        assertThat(ParametrageParDefaut.projeter(5, 5, 3)).isEqualTo(3);
        assertThat(ParametrageParDefaut.projeter(3, 3, 5)).isEqualTo(5);
        assertThat(ParametrageParDefaut.projeter(2, 5, 10)).isEqualTo(3);
        assertThat(ReglagesRisquesService.borne01(1.4)).isEqualTo(1);
        assertThat(ReglagesRisquesService.borne01(-0.2)).isEqualTo(0);
    }

    @Test
    @DisplayName("Les libellés livrés couvrent les deux axes ; la décision attendue de chaque niveau est livrée")
    void livraison() {
        assertThat(livres.libelle(AxeEchelle.PROBABILITE, 5)).isEqualTo("Quasi certain");
        assertThat(livres.libelle(AxeEchelle.GRAVITE, 1)).isEqualTo("Négligeable");
        assertThat(ParametrageParDefaut.libelles(3, 10)).hasSize(13);
        assertThat(livres.regleDe(NiveauCriticite.CRITIQUE).getDecideur()).isEqualTo("Direction générale");
        assertThat(livres.regleDe(NiveauCriticite.FAIBLE).getAcceptabilite()).isEqualTo(Acceptabilite.ACCEPTABLE);
    }
}
