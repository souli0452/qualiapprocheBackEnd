package com.qualiapproche.contexte.service;

import com.qualiapproche.contexte.entities.ConfigurationEnjeux;
import com.qualiapproche.contexte.entities.Enjeu;
import com.qualiapproche.contexte.entities.Revue;
import com.qualiapproche.contexte.enumeration.DecisionDeRevue;
import com.qualiapproche.contexte.enumeration.NiveauPertinence;
import com.qualiapproche.contexte.enumeration.Priorite;
import com.qualiapproche.contexte.enumeration.StrategieReponse;

import java.util.ArrayList;
import java.util.List;

/** Ce qu'il manque à une revue pour être soumise, et ce qui la mènera devant la direction. */
final class ControleDeLaRevue {

    private ControleDeLaRevue() {
    }

    static List<String> manquants(Enjeu enjeu, Revue revue, EtatDuTraitement traitement) {
        List<String> manquants = new ArrayList<>();
        exiger(manquants, revue.getEvaluationId(), "Nouvelle évaluation de la pertinence");
        exiger(manquants, revue.getEvolution(), "Évolution constatée");
        exiger(manquants, revue.getDecision(), "Suite à donner à l'enjeu");
        DecisionDeRevue decision = revue.getDecision();
        boolean change = enjeu.getNiveauPertinence() != revue.getPertinenceAvant();
        if (revue.getMotifDecision() == null && (change || decision == DecisionDeRevue.ARCHIVER)) {
            manquants.add(change ? "Motif du changement de pertinence" : "Motif de l'archivage");
        }
        if (decision == null || revue.getEvaluationId() == null) {
            return manquants;
        }
        accorder(manquants, enjeu.getNiveauPertinence(), decision, change);
        boolean brouillons = !traitement.enPreparation().actions().isEmpty();
        if (decision != DecisionDeRevue.RELANCER && brouillons) {
            manquants.add("Retrait des actions au brouillon, ou relance du traitement");
        }
        if (traitement.actions().stream().anyMatch(a -> a.getStatut().enCours())
                && (decision == DecisionDeRevue.NON_PERTINENT || decision == DecisionDeRevue.ARCHIVER)) {
            manquants.add("Annulation des actions encore en cours");
        }
        if (decision == DecisionDeRevue.ARCHIVER) {
            return manquants;
        }
        manquants.addAll(ControleDeLaFiche.manquantsHorsPlan(enjeu));
        manquants.addAll(plan(enjeu, decision, change, traitement));
        return manquants;
    }

    /** Un enjeu de priorité haute qui cesse d'être pertinent, ou le devient ; un budget au-delà du seuil (RG-ENJ-046). */
    static List<String> casDArbitrage(Enjeu enjeu, Revue revue, ConfigurationEnjeux reglages, EtatDuTraitement traitement) {
        List<String> cas = new ArrayList<>();
        if (reglages.isArbitrageHaute() && enjeu.getNiveauPertinence() != revue.getPertinenceAvant()
                && (enjeu.getPriorite() == Priorite.HAUTE || revue.getPrioriteAvant() == Priorite.HAUTE)) {
            cas.add("Changement de pertinence d'un enjeu de priorité haute");
        }
        if (relance(revue) && traitement.enPreparation().budgetEstime().compareTo(reglages.getSeuilBudgetArbitrage()) > 0) {
            cas.add("Budget des nouvelles actions supérieur au seuil");
        }
        return cas;
    }

    static boolean relance(Revue revue) {
        return revue.getDecision() == DecisionDeRevue.RELANCER;
    }

    /** La suite proposée ne peut pas contredire l'évaluation qui vient d'être faite. */
    private static void accorder(List<String> manquants, NiveauPertinence niveau, DecisionDeRevue decision, boolean change) {
        boolean pertinent = niveau == NiveauPertinence.PERTINENT;
        boolean accord = switch (decision) {
            case MAINTENIR -> !change;
            case MODIFIER -> pertinent || !change;
            case NON_PERTINENT -> !pertinent;
            case RELANCER -> pertinent;
            case ARCHIVER -> true;
        };
        if (!accord) {
            manquants.add("Une suite qui s'accorde avec l'évaluation : l'enjeu vient d'être jugé « " + niveau.libelle() + " »");
        }
    }

    /** Le plan n'est contrôlé que s'il est en jeu : traitement relancé, ou enjeu devenu pertinent. */
    private static List<String> plan(Enjeu enjeu, DecisionDeRevue decision, boolean change, EtatDuTraitement traitement) {
        boolean appelleDesActions = traitement.plan() != null && traitement.plan().getStrategie() != StrategieReponse.SURVEILLER;
        if (decision == DecisionDeRevue.RELANCER) {
            return traitement.plan() != null && !appelleDesActions ? List.of("Une stratégie de réponse qui appelle des actions")
                    : ControleDuPlan.manquants(enjeu, traitement.enPreparation());
        }
        if (enjeu.getNiveauPertinence() != NiveauPertinence.PERTINENT || !change) {
            return List.of();
        }
        return appelleDesActions ? List.of("La relance du traitement, que la stratégie choisie appelle")
                : ControleDuPlan.manquants(enjeu, traitement.enPreparation());
    }

    private static void exiger(List<String> manquants, Object valeur, String libelle) {
        if (valeur == null) {
            manquants.add(libelle);
        }
    }
}
