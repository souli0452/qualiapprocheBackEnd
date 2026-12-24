package com.qualiapproche.contexte.service;

import com.qualiapproche.contexte.entities.ConfigurationEnjeux;
import com.qualiapproche.contexte.entities.Enjeu;
import com.qualiapproche.contexte.entities.Revue;
import com.qualiapproche.contexte.enumeration.ResultatEfficacite;
import com.qualiapproche.contexte.enumeration.StatutEnjeu;

import java.util.Arrays;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

/** Les faits que lisent les conditions du circuit ENJEU ({@code WorkflowDataInitializer} du moteur). */
enum FaitsDeLEnjeu {
    ENJEU_FICHE_COMPLETE,
    ENJEU_EVALUATION_COMPLETE,
    /** L'un ou l'autre une fois l'évaluation complète : le responsable qualité n'a qu'une issue favorable ouverte. */
    ENJEU_SANS_ARBITRAGE,
    ENJEU_ARBITRAGE_REQUIS,
    /** Le troisième aiguillage de la validation : un plan à engager, sans que la direction ait à trancher. */
    ENJEU_TRAITEMENT_SANS_ARBITRAGE,
    /** L'un ou l'autre devant la direction, qui confirme avec ou sans plan à engager. */
    ENJEU_A_TRAITER,
    ENJEU_SANS_TRAITEMENT,
    /** Le moteur passe seul à l'évaluation quand ce fait devient vrai : il n'est établi que pendant le traitement. */
    ENJEU_ACTIONS_SOLDEES,
    ENJEU_EFFICACITE_EVALUEE,
    ENJEU_PLAN_EFFICACE,
    ENJEU_PLAN_NON_EFFICACE,
    /** La revue en cours est instruite ; les faits d'aiguillage se lisent alors d'après elle. */
    ENJEU_REVUE_COMPLETE;

    static Set<FaitsDeLEnjeu> etablis(Enjeu enjeu, ConfigurationEnjeux reglages, EtatDuTraitement traitement) {
        Set<FaitsDeLEnjeu> faits = new TreeSet<>();
        if (ControleDeLaFiche.manquantsPourSoumettre(enjeu).isEmpty()) {
            faits.add(ENJEU_FICHE_COMPLETE);
        }
        if (ControleDeLaFiche.manquantsPourValider(enjeu, traitement).isEmpty()) {
            faits.add(ENJEU_EVALUATION_COMPLETE);
            aiguiller(faits, !ControleDeLaFiche.casDArbitrage(enjeu, reglages, traitement).isEmpty(), traitement.aTraiter(enjeu));
        }
        if (enjeu.getStatut() == StatutEnjeu.EN_TRAITEMENT && traitement.actionsTerminees()) {
            faits.add(ENJEU_ACTIONS_SOLDEES);
        }
        if (enjeu.getStatut() == StatutEnjeu.A_EVALUER_EFFICACITE && traitement.prouvee()) {
            faits.add(ENJEU_EFFICACITE_EVALUEE);
            faits.add(traitement.evaluation().getResultat() == ResultatEfficacite.EFFICACE ? ENJEU_PLAN_EFFICACE : ENJEU_PLAN_NON_EFFICACE);
        }
        return faits;
    }

    /** Pendant une revue, c'est ce qu'elle propose qui ouvre les issues du circuit. */
    static Set<FaitsDeLEnjeu> etablisEnRevue(Enjeu enjeu, Revue revue, ConfigurationEnjeux reglages, EtatDuTraitement traitement) {
        Set<FaitsDeLEnjeu> faits = new TreeSet<>();
        if (ControleDeLaRevue.manquants(enjeu, revue, traitement).isEmpty()) {
            faits.add(ENJEU_REVUE_COMPLETE);
            aiguiller(faits, !ControleDeLaRevue.casDArbitrage(enjeu, revue, reglages, traitement).isEmpty(),
                    ControleDeLaRevue.relance(revue));
        }
        return faits;
    }

    private static void aiguiller(Set<FaitsDeLEnjeu> faits, boolean arbitrage, boolean aTraiter) {
        if (arbitrage) {
            faits.add(ENJEU_ARBITRAGE_REQUIS);
        } else {
            faits.add(aTraiter ? ENJEU_TRAITEMENT_SANS_ARBITRAGE : ENJEU_SANS_ARBITRAGE);
        }
        faits.add(aTraiter ? ENJEU_A_TRAITER : ENJEU_SANS_TRAITEMENT);
    }

    static String ecrire(Set<FaitsDeLEnjeu> faits) {
        return faits.stream().map(Enum::name).collect(Collectors.joining(","));
    }

    static Set<FaitsDeLEnjeu> lire(String ecrits) {
        return ecrits == null || ecrits.isBlank() ? new TreeSet<>()
                : Arrays.stream(ecrits.split(",")).map(FaitsDeLEnjeu::valueOf).collect(Collectors.toCollection(TreeSet::new));
    }
}
