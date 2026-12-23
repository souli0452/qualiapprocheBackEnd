package com.qualiapproche.contexte.service;

import com.qualiapproche.common.plan.StatutAction;
import com.qualiapproche.contexte.Fiches;
import com.qualiapproche.contexte.entities.ActionEnjeu;
import com.qualiapproche.contexte.entities.ConfigurationEnjeux;
import com.qualiapproche.contexte.entities.Enjeu;
import com.qualiapproche.contexte.entities.EvaluationEfficacite;
import com.qualiapproche.contexte.entities.PlanTraitement;
import com.qualiapproche.contexte.enumeration.NiveauPertinence;
import com.qualiapproche.contexte.enumeration.OrigineEnjeu;
import com.qualiapproche.contexte.enumeration.Priorite;
import com.qualiapproche.contexte.enumeration.ResultatEfficacite;
import com.qualiapproche.contexte.enumeration.SensInfluence;
import com.qualiapproche.contexte.enumeration.StatutEnjeu;
import com.qualiapproche.contexte.enumeration.StrategieReponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class FaitsDeLEnjeuTest {

    private final ConfigurationEnjeux reglages = Fiches.reglages();

    @Test
    @DisplayName("Une fiche incomplète ne se soumet pas, et dit ce qui manque (TST-ENJ-02)")
    void ficheIncomplete() {
        Enjeu e = Fiches.complete(StatutEnjeu.BROUILLON);
        assertThat(FaitsDeLEnjeu.etablis(e, reglages, EtatDuTraitement.AUCUN)).containsExactly(FaitsDeLEnjeu.ENJEU_FICHE_COMPLETE);

        e.setCategorieId(null);
        e.setLieClimat(true);
        e.setOrigine(OrigineEnjeu.AUTRE);

        assertThat(FaitsDeLEnjeu.etablis(e, reglages, EtatDuTraitement.AUCUN)).isEmpty();
        assertThat(ControleDeLaFiche.manquantsPourSoumettre(e)).containsExactly("Catégorie", "Précision de l'origine",
                "Explication du lien avec les changements climatiques");
    }

    @Test
    @DisplayName("Un enjeu pertinent exige processus, repère, influence et surveillance ; un non pertinent, non")
    void evaluationComplete() {
        Enjeu e = Fiches.complete(StatutEnjeu.EN_EVALUATION);
        e.setNiveauPertinence(NiveauPertinence.NON_PERTINENT);
        assertThat(ControleDeLaFiche.manquantsPourValider(e, EtatDuTraitement.AUCUN)).isEmpty();

        e.setNiveauPertinence(NiveauPertinence.PERTINENT);
        assertThat(ControleDeLaFiche.manquantsPourValider(e, EtatDuTraitement.AUCUN)).hasSize(7);
        assertThat(FaitsDeLEnjeu.etablis(e, reglages, EtatDuTraitement.AUCUN)).containsExactly(FaitsDeLEnjeu.ENJEU_FICHE_COMPLETE);
    }

    @Test
    @DisplayName("Un seul des deux aiguillages est établi, selon les cas d'arbitrage que l'organisme retient")
    void arbitrage() {
        Enjeu moyenne = Fiches.evalue(Priorite.MOYENNE);
        assertThat(FaitsDeLEnjeu.etablis(moyenne, reglages, surveiller(moyenne)))
                .contains(FaitsDeLEnjeu.ENJEU_SANS_ARBITRAGE).doesNotContain(FaitsDeLEnjeu.ENJEU_ARBITRAGE_REQUIS);
        Enjeu haute = Fiches.evalue(Priorite.HAUTE);
        assertThat(FaitsDeLEnjeu.etablis(haute, reglages, surveiller(haute)))
                .contains(FaitsDeLEnjeu.ENJEU_ARBITRAGE_REQUIS).doesNotContain(FaitsDeLEnjeu.ENJEU_SANS_ARBITRAGE);

        reglages.setArbitrageHaute(false);
        assertThat(FaitsDeLEnjeu.etablis(haute, reglages, surveiller(haute))).contains(FaitsDeLEnjeu.ENJEU_SANS_ARBITRAGE);
        haute.setConfidentiel(true);
        haute.setLieClimat(true);
        haute.setLieClimatExplication("Sécheresses");
        assertThat(ControleDeLaFiche.casDArbitrage(haute, reglages, EtatDuTraitement.AUCUN)).hasSize(2);
    }

    @Test
    void aller_retour() {
        Enjeu e = Fiches.evalue(Priorite.HAUTE);
        Set<FaitsDeLEnjeu> faits = FaitsDeLEnjeu.etablis(e, reglages, surveiller(e));
        assertThat(FaitsDeLEnjeu.lire(FaitsDeLEnjeu.ecrire(faits))).isEqualTo(faits);
        assertThat(FaitsDeLEnjeu.lire(null)).isEmpty();
    }

    private static EtatDuTraitement surveiller(Enjeu e) {
        return new EtatDuTraitement(Fiches.plan(e, StrategieReponse.SURVEILLER), List.of(), null, false);
    }

    private static EtatDuTraitement traiter(Enjeu e, ActionEnjeu... actions) {
        return new EtatDuTraitement(Fiches.plan(e, StrategieReponse.S_ADAPTER), List.of(actions), null, false);
    }

    @Test
    @DisplayName("Une stratégie sans action, ou une action incomplète, bloque la soumission en disant quoi (TST-ENJ-100, 103)")
    void planIncomplet() {
        Enjeu e = Fiches.evalue(Priorite.MOYENNE);
        assertThat(ControleDuPlan.manquants(e, traiter(e))).containsExactly("Au moins une action");

        ActionEnjeu action = Fiches.action(e);
        action.setCritereEfficacite(null);
        assertThat(ControleDuPlan.manquants(e, traiter(e, action)))
                .containsExactly("Action « Raccorder la facturation » : Critère d'efficacité");
        assertThat(FaitsDeLEnjeu.etablis(e, reglages, traiter(e, action))).containsExactly(FaitsDeLEnjeu.ENJEU_FICHE_COMPLETE);
    }

    @Test
    @DisplayName("« Surveiller seulement » se justifie et mène droit à la surveillance (TST-ENJ-101)")
    void surveillerSeulement() {
        Enjeu e = Fiches.evalue(Priorite.MOYENNE);
        assertThat(FaitsDeLEnjeu.etablis(e, reglages, surveiller(e)))
                .contains(FaitsDeLEnjeu.ENJEU_SANS_ARBITRAGE, FaitsDeLEnjeu.ENJEU_SANS_TRAITEMENT);

        EtatDuTraitement court = surveiller(e);
        court.plan().setJustificationStrategie("Rien à faire");
        assertThat(ControleDuPlan.manquants(e, court)).hasSize(1);
    }

    @Test
    @DisplayName("Atténuer un enjeu favorable demande une justification (TST-ENJ-102)")
    void strategieInhabituelle() {
        Enjeu e = Fiches.evalue(Priorite.MOYENNE);
        e.setSens(SensInfluence.FAVORABLE);
        EtatDuTraitement traitement = traiter(e, Fiches.action(e));
        assertThat(ControleDuPlan.manquants(e, traitement)).singleElement().asString().contains("Justification");

        traitement.plan().setJustificationStrategie("L'avantage actuel masque une dépendance.");
        assertThat(ControleDuPlan.manquants(e, traitement)).isEmpty();
    }

    @Test
    @DisplayName("Un budget au-delà du seuil passe devant la direction, qui confirme avec le plan (TST-ENJ-106)")
    void budget() {
        Enjeu e = Fiches.evalue(Priorite.MOYENNE);
        ActionEnjeu action = Fiches.action(e);
        assertThat(FaitsDeLEnjeu.etablis(e, reglages, traiter(e, action)))
                .contains(FaitsDeLEnjeu.ENJEU_TRAITEMENT_SANS_ARBITRAGE, FaitsDeLEnjeu.ENJEU_A_TRAITER)
                .doesNotContain(FaitsDeLEnjeu.ENJEU_SANS_ARBITRAGE, FaitsDeLEnjeu.ENJEU_ARBITRAGE_REQUIS);

        action.setBudgetEstime(new BigDecimal("6000000"));
        assertThat(FaitsDeLEnjeu.etablis(e, reglages, traiter(e, action)))
                .contains(FaitsDeLEnjeu.ENJEU_ARBITRAGE_REQUIS, FaitsDeLEnjeu.ENJEU_A_TRAITER)
                .doesNotContain(FaitsDeLEnjeu.ENJEU_TRAITEMENT_SANS_ARBITRAGE);
    }

    @Test
    @DisplayName("Le traitement s'achève quand toutes les actions sont soldées ou annulées, et une relance en attend de nouvelles (TST-ENJ-108)")
    void actionsSoldees() {
        Enjeu e = Fiches.evalue(Priorite.MOYENNE);
        e.setStatut(StatutEnjeu.EN_TRAITEMENT);
        ActionEnjeu premiere = Fiches.action(e);
        ActionEnjeu seconde = Fiches.action(e);
        premiere.setStatut(StatutAction.SOLDEE);
        seconde.setStatut(StatutAction.EFFICACITE_A_MESURER);
        EtatDuTraitement traitement = traiter(e, premiere, seconde);
        assertThat(FaitsDeLEnjeu.etablis(e, reglages, traitement)).doesNotContain(FaitsDeLEnjeu.ENJEU_ACTIONS_SOLDEES);
        assertThat(traitement.avancement()).isEqualTo(50);

        seconde.setStatut(StatutAction.ANNULEE);
        assertThat(FaitsDeLEnjeu.etablis(e, reglages, traitement)).contains(FaitsDeLEnjeu.ENJEU_ACTIONS_SOLDEES);

        traitement.plan().setNbBoucles(1);
        assertThat(FaitsDeLEnjeu.etablis(e, reglages, traitement)).doesNotContain(FaitsDeLEnjeu.ENJEU_ACTIONS_SOLDEES);
    }

    @Test
    @DisplayName("L'évaluation du plan ne compte qu'avec sa preuve, et ouvre l'issue qui correspond à son résultat")
    void efficacite() {
        Enjeu e = Fiches.evalue(Priorite.MOYENNE);
        e.setStatut(StatutEnjeu.A_EVALUER_EFFICACITE);
        EvaluationEfficacite evaluation = new EvaluationEfficacite();
        evaluation.setResultat(ResultatEfficacite.PARTIELLEMENT_EFFICACE);
        PlanTraitement plan = Fiches.plan(e, StrategieReponse.S_ADAPTER);
        assertThat(FaitsDeLEnjeu.etablis(e, reglages, new EtatDuTraitement(plan, List.of(), evaluation, false)))
                .doesNotContain(FaitsDeLEnjeu.ENJEU_EFFICACITE_EVALUEE);
        assertThat(FaitsDeLEnjeu.etablis(e, reglages, new EtatDuTraitement(plan, List.of(), evaluation, true)))
                .contains(FaitsDeLEnjeu.ENJEU_EFFICACITE_EVALUEE, FaitsDeLEnjeu.ENJEU_PLAN_NON_EFFICACE)
                .doesNotContain(FaitsDeLEnjeu.ENJEU_PLAN_EFFICACE);
    }
}
