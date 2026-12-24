package com.qualiapproche.contexte.service;

import com.qualiapproche.common.plan.StatutAction;
import com.qualiapproche.contexte.Fiches;
import com.qualiapproche.contexte.entities.ActionEnjeu;
import com.qualiapproche.contexte.entities.ConfigurationEnjeux;
import com.qualiapproche.contexte.entities.Enjeu;
import com.qualiapproche.contexte.entities.Revue;
import com.qualiapproche.contexte.enumeration.DecisionDeRevue;
import com.qualiapproche.contexte.enumeration.NiveauPertinence;
import com.qualiapproche.contexte.enumeration.Priorite;
import com.qualiapproche.contexte.enumeration.StrategieReponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class ControleDeLaRevueTest {

    private final Enjeu enjeu = Fiches.evalue(Priorite.MOYENNE);
    private final ConfigurationEnjeux reglages = Fiches.reglages();

    private Revue revue(DecisionDeRevue decision) {
        Revue r = new Revue();
        r.setPertinenceAvant(NiveauPertinence.PERTINENT);
        r.setPrioriteAvant(Priorite.MOYENNE);
        r.setEvaluationId(UUID.randomUUID());
        r.setEvolution("Situation stable");
        r.setDecision(decision);
        return r;
    }

    private EtatDuTraitement traitement(StrategieReponse strategie, ActionEnjeu... actions) {
        return new EtatDuTraitement(Fiches.plan(enjeu, strategie), List.of(actions), null, false);
    }

    @Test
    @DisplayName("Une revue ne se soumet pas sans nouvelle évaluation, évolution ni décision")
    void vide() {
        assertThat(ControleDeLaRevue.manquants(enjeu, new Revue(), EtatDuTraitement.AUCUN))
                .contains("Nouvelle évaluation de la pertinence", "Évolution constatée", "Suite à donner à l'enjeu");
    }

    @Test
    @DisplayName("Maintenir un enjeu inchangé ouvre la validation simple, même si ses actions passées sont soldées")
    void maintenir() {
        ActionEnjeu soldee = Fiches.action(enjeu);
        soldee.setStatut(StatutAction.SOLDEE);

        assertThat(FaitsDeLEnjeu.etablisEnRevue(enjeu, revue(DecisionDeRevue.MAINTENIR), reglages, traitement(StrategieReponse.ATTENUER, soldee)))
                .containsExactlyInAnyOrder(FaitsDeLEnjeu.ENJEU_REVUE_COMPLETE, FaitsDeLEnjeu.ENJEU_SANS_ARBITRAGE,
                        FaitsDeLEnjeu.ENJEU_SANS_TRAITEMENT);
    }

    @Test
    @DisplayName("Un enjeu prioritaire qui cesse d'être pertinent se justifie et passe devant la direction (RG-ENJ-046)")
    void perteDePertinence() {
        enjeu.setNiveauPertinence(NiveauPertinence.NON_PERTINENT);
        enjeu.setPriorite(null);
        Revue r = revue(DecisionDeRevue.NON_PERTINENT);
        r.setPrioriteAvant(Priorite.HAUTE);
        assertThat(ControleDeLaRevue.manquants(enjeu, r, EtatDuTraitement.AUCUN)).containsExactly("Motif du changement de pertinence");

        r.setMotifDecision("La loi est abrogée");

        assertThat(FaitsDeLEnjeu.etablisEnRevue(enjeu, r, reglages, EtatDuTraitement.AUCUN))
                .contains(FaitsDeLEnjeu.ENJEU_ARBITRAGE_REQUIS).doesNotContain(FaitsDeLEnjeu.ENJEU_SANS_ARBITRAGE);
    }

    @Test
    @DisplayName("La suite proposée ne contredit pas l'évaluation")
    void contradiction() {
        assertThat(ControleDeLaRevue.manquants(enjeu, revue(DecisionDeRevue.NON_PERTINENT), EtatDuTraitement.AUCUN))
                .anyMatch(m -> m.startsWith("Une suite qui s'accorde"));
    }

    @Test
    @DisplayName("Relancer un traitement demande de nouvelles actions ; les brouillons ne restent pas sans relance")
    void relance() {
        ActionEnjeu soldee = Fiches.action(enjeu);
        soldee.setStatut(StatutAction.SOLDEE);
        assertThat(ControleDeLaRevue.manquants(enjeu, revue(DecisionDeRevue.RELANCER), traitement(StrategieReponse.ATTENUER, soldee)))
                .contains("Au moins une action");

        EtatDuTraitement prepare = traitement(StrategieReponse.ATTENUER, soldee, Fiches.action(enjeu));
        assertThat(FaitsDeLEnjeu.etablisEnRevue(enjeu, revue(DecisionDeRevue.RELANCER), reglages, prepare))
                .contains(FaitsDeLEnjeu.ENJEU_TRAITEMENT_SANS_ARBITRAGE, FaitsDeLEnjeu.ENJEU_A_TRAITER);
        assertThat(ControleDeLaRevue.manquants(enjeu, revue(DecisionDeRevue.MAINTENIR), prepare))
                .containsExactly("Retrait des actions au brouillon, ou relance du traitement");
    }
}
