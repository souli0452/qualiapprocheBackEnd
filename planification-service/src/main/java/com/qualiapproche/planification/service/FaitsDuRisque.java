package com.qualiapproche.planification.service;

import com.qualiapproche.planification.dto.Evaluation;
import com.qualiapproche.planification.entities.ReglagesRisques;
import com.qualiapproche.planification.entities.Risque;
import com.qualiapproche.planification.enumeration.OptionTraitement;
import com.qualiapproche.planification.enumeration.TypeCotation;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Les faits que le module déclare au moteur de circuits d'après la fiche d'un risque.
 *
 * <p>Le moteur n'aiguille pas de lui-même : à la validation, trois actions approuvent (traiter,
 * accepter, transmettre à la direction) et seule celle dont le fait est établi se franchit. Les
 * noms sont ceux du circuit livré ({@code WorkflowDataInitializer.circuitRisqueParDefaut}).</p>
 */
public enum FaitsDuRisque {
    /** Les champs exigés à la soumission sont renseignés (réponse n° 16). */
    RISQUE_FICHE_COMPLETE,
    /** Causes, conséquences, cotations brute et actuelle, option, et cible ou justification. */
    RISQUE_ANALYSE_COMPLETE,
    /** Traiter, dans l'appétence (ou sans arbitrage de la direction). */
    RISQUE_VERS_TRAITEMENT,
    /** Accepter, dans l'appétence (ou sans arbitrage de la direction). */
    RISQUE_VERS_ACCEPTATION,
    /** Hors appétence avec arbitrage de la direction requis (réponse n° 6). */
    RISQUE_VERS_ARBITRAGE,
    RISQUE_OPTION_TRAITER,
    RISQUE_OPTION_ACCEPTER,
    /** La criticité actuelle atteint la cible. */
    RISQUE_CIBLE_ATTEINTE,
    RISQUE_CIBLE_NON_ATTEINTE,
    /**
     * La clôture est permise (réponse n° 9) : la criticité actuelle est revenue dans l'appétence
     * et aucune action du risque n'est en cours. Un seul fait, car le moteur ne garde qu'une
     * condition par décision.
     */
    RISQUE_CLOTURABLE,
    /**
     * Le risque a des plans d'action, et tous sont soldés : le traitement est réalisé
     * (PLANS_ACTION_COMPLETS de la réponse C4, nommé ici comme les autres faits du risque).
     */
    RISQUE_PLANS_SOLDES,
    /** Aucun plan non soldé ne bloque la clôture ; vrai également lorsqu'il n'y a aucun plan. */
    RISQUE_AUCUN_PLAN_NON_SOLDE,
    /**
     * Revue (circuit de revue, réponse C10) : la criticité actuelle, cotée depuis l'ouverture de la
     * réévaluation, atteint la cible — ou, sans cible (risque accepté), reste dans l'appétence.
     */
    RISQUE_REVUE_MAITRISE,
    /** Revue : la criticité actuelle, cotée depuis l'ouverture de la réévaluation, n'est plus maîtrisée. */
    RISQUE_REVUE_A_TRAITER;

    /** Chaque fait, établi ou non, pour cette fiche et ces réglages. */
    public static Map<FaitsDuRisque, Boolean> etablir(Risque r, ReglagesRisques reglages) {
        OptionTraitement option = r.getOptionTraitement();
        boolean accepter = option == OptionTraitement.ACCEPTER;
        boolean traiter = option != null && !accepter;
        boolean fiche = RisqueService.manquants(r).isEmpty();
        boolean analyse = fiche && !r.getCauses().isEmpty() && !r.getConsequences().isEmpty()
                && r.getScoreBrut() != null && r.getScoreActuel() != null && option != null
                && (accepter ? r.getJustificationTraitement() != null : r.getScoreCible() != null);
        Evaluation courant = reglages.evaluer(r.coteCourante());
        boolean arbitrage = reglages.isArbitrageDirection() && courant != null && courant.horsAppetence();
        Evaluation actuel = reglages.evaluer(r.cote(TypeCotation.ACTUELLE));
        Evaluation cible = reglages.evaluer(r.cote(TypeCotation.CIBLE));

        Map<FaitsDuRisque, Boolean> faits = new LinkedHashMap<>();
        faits.put(RISQUE_FICHE_COMPLETE, fiche);
        faits.put(RISQUE_ANALYSE_COMPLETE, analyse);
        // Une voie de validation ne s'ouvre que sur une analyse complète : la fiche peut encore être
        // modifiée pendant la validation, et une cotation retirée ne doit pas laisser la voie ouverte.
        faits.put(RISQUE_VERS_TRAITEMENT, analyse && traiter && !arbitrage);
        faits.put(RISQUE_VERS_ACCEPTATION, analyse && accepter && !arbitrage);
        faits.put(RISQUE_VERS_ARBITRAGE, analyse && arbitrage);
        faits.put(RISQUE_OPTION_TRAITER, traiter);
        faits.put(RISQUE_OPTION_ACCEPTER, accepter);
        faits.put(RISQUE_CIBLE_ATTEINTE, actuel != null && cible != null && actuel.auPlus(cible));
        faits.put(RISQUE_CIBLE_NON_ATTEINTE, actuel != null && cible != null && !actuel.auPlus(cible));
        boolean aucunPlanNonSolde = r.getPlansSoldes() >= r.getPlansTotal();
        faits.put(RISQUE_CLOTURABLE, actuel != null && !actuel.horsAppetence() && aucunPlanNonSolde);
        faits.put(RISQUE_PLANS_SOLDES, r.getPlansTotal() > 0 && r.getPlansSoldes() >= r.getPlansTotal());
        faits.put(RISQUE_AUCUN_PLAN_NON_SOLDE, aucunPlanNonSolde);
        boolean reevalue = r.reevalue() && actuel != null;
        boolean maitrise = reevalue && (cible != null ? actuel.auPlus(cible) : !actuel.horsAppetence());
        faits.put(RISQUE_REVUE_MAITRISE, maitrise);
        faits.put(RISQUE_REVUE_A_TRAITER, reevalue && !maitrise);
        return faits;
    }

    /** Les faits établis, écrits comme la fiche les garde : triés, séparés par des virgules. */
    static String ecrire(Map<FaitsDuRisque, Boolean> faits) {
        Set<String> etablis = new TreeSet<>();
        faits.forEach((fait, etabli) -> {
            if (Boolean.TRUE.equals(etabli)) {
                etablis.add(fait.name());
            }
        });
        return String.join(",", etablis);
    }

    static Set<String> lire(String ecrits) {
        Set<String> faits = new TreeSet<>();
        if (ecrits != null && !ecrits.isBlank()) {
            faits.addAll(Arrays.asList(ecrits.split(",")));
        }
        return faits;
    }
}
