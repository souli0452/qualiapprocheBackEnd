package com.qualiapproche.contexte.service;

import com.qualiapproche.common.plan.StatutAction;
import com.qualiapproche.contexte.entities.ActionEnjeu;
import com.qualiapproche.contexte.entities.Enjeu;
import com.qualiapproche.contexte.entities.EvaluationEfficacite;
import com.qualiapproche.contexte.entities.PlanTraitement;
import com.qualiapproche.contexte.enumeration.NiveauPertinence;
import com.qualiapproche.contexte.enumeration.StrategieReponse;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

/**
 * Le plan d'un enjeu tel qu'il est : sa stratégie, ses actions, sa dernière évaluation. Le circuit,
 * les contrôles et l'écran en tirent la même lecture.
 *
 * @param evaluation la dernière évaluation de la boucle en cours, ou {@code null}
 * @param prouvee    une preuve appuie cette évaluation
 */
record EtatDuTraitement(PlanTraitement plan, List<ActionEnjeu> actions, EvaluationEfficacite evaluation, boolean prouvee) {

    static final EtatDuTraitement AUCUN = new EtatDuTraitement(null, List.of(), null, false);

    /** Les actions qui comptent : une annulée ne pèse plus sur rien. */
    List<ActionEnjeu> retenues() {
        return actions.stream().filter(a -> a.getStatut() != StatutAction.ANNULEE).toList();
    }

    /** Le même plan, réduit aux actions qui ne sont pas engagées : ce qu'une revue s'apprête à lancer. */
    EtatDuTraitement enPreparation() {
        return new EtatDuTraitement(plan, actions.stream().filter(a -> a.getStatut() == StatutAction.BROUILLON).toList(),
                evaluation, prouvee);
    }

    /** Un enjeu pertinent dont la stratégie appelle des actions. */
    boolean aTraiter(Enjeu enjeu) {
        return enjeu.getNiveauPertinence() == NiveauPertinence.PERTINENT && plan != null
                && plan.getStrategie() != StrategieReponse.SURVEILLER;
    }

    /** Le budget du plan est la somme de ceux de ses actions (RG-ENJ-162). */
    BigDecimal budgetEstime() {
        return somme(ActionEnjeu::getBudgetEstime);
    }

    BigDecimal budgetConsomme() {
        return somme(ActionEnjeu::getBudgetConsomme);
    }

    private BigDecimal somme(Function<ActionEnjeu, BigDecimal> montant) {
        return retenues().stream().map(montant).filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** La part des actions soldées, en pourcentage. */
    int avancement() {
        List<ActionEnjeu> retenues = retenues();
        return retenues.isEmpty() ? 0
                : (int) (100 * retenues.stream().filter(a -> a.getStatut() == StatutAction.SOLDEE).count() / retenues.size());
    }

    /**
     * Le traitement est réalisé : la boucle en cours a eu des actions, et aucune n'est encore ouverte.
     * Une relance sans action nouvelle ne l'est donc pas (RG-ENJ-157).
     */
    boolean actionsTerminees() {
        return plan != null && actions.stream().anyMatch(a -> a.getBoucle() == plan.getNbBoucles())
                && actions.stream().allMatch(a -> a.getStatut().terminee());
    }
}
