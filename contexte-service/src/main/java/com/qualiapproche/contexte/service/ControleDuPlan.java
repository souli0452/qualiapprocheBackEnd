package com.qualiapproche.contexte.service;

import com.qualiapproche.contexte.entities.ActionEnjeu;
import com.qualiapproche.contexte.entities.Enjeu;
import com.qualiapproche.contexte.entities.PlanTraitement;
import com.qualiapproche.contexte.enumeration.StrategieReponse;
import com.qualiapproche.contexte.utils.Saisie;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/** Ce qu'il manque à un plan de traitement et à ses actions pour être soumis (RG-ENJ-150 à 154). */
final class ControleDuPlan {

    static final int JUSTIFICATION_MIN = 30;

    private ControleDuPlan() {
    }

    static List<String> manquants(Enjeu enjeu, EtatDuTraitement traitement) {
        List<String> manquants = new ArrayList<>();
        PlanTraitement plan = traitement.plan();
        if (plan == null) {
            manquants.add("Stratégie de réponse");
            return manquants;
        }
        List<ActionEnjeu> actions = traitement.retenues();
        String justification = plan.getJustificationStrategie();
        if (plan.getStrategie() == StrategieReponse.SURVEILLER) {
            if (justification == null || justification.length() < JUSTIFICATION_MIN) {
                manquants.add("Justification de la stratégie « Surveiller seulement » (" + JUSTIFICATION_MIN + " caractères au moins)");
            }
            if (!actions.isEmpty()) {
                manquants.add("Une stratégie qui appelle les actions saisies, ou leur retrait");
            }
            return manquants;
        }
        if (!plan.getStrategie().convientA(enjeu.getSens()) && justification == null) {
            manquants.add("Justification de la stratégie, inhabituelle pour un enjeu « " + enjeu.getSens().libelle() + " »");
        }
        exiger(manquants, plan.getObjectif(), "Objectif du plan");
        exiger(manquants, plan.getCritereEfficacite(), "Critère d'efficacité du plan");
        exiger(manquants, plan.getDateEvaluationPrevue(), "Date prévue d'évaluation du plan");
        if (actions.isEmpty()) {
            manquants.add("Au moins une action");
        }
        for (ActionEnjeu action : actions) {
            List<String> absents = manquants(action);
            if (!absents.isEmpty()) {
                manquants.add("Action « " + action.getIntitule() + " » : " + String.join(", ", absents));
            }
        }
        LocalDate derniere = derniereVerification(actions);
        if (plan.getDateEvaluationPrevue() != null && derniere != null && plan.getDateEvaluationPrevue().isBefore(derniere)) {
            manquants.add("Date d'évaluation du plan postérieure à la dernière vérification d'action");
        }
        return manquants;
    }

    static List<String> manquants(ActionEnjeu a) {
        List<String> manquants = new ArrayList<>();
        exiger(manquants, a.getDescription(), "Description");
        exiger(manquants, a.getTypeAction(), "Type d'action");
        exiger(manquants, a.getProcessusId(), "Processus de mise en œuvre");
        exiger(manquants, a.getResponsableId(), "Responsable de l'action");
        exiger(manquants, a.getDateDebutPrevue(), "Date de début");
        exiger(manquants, a.getDateEcheance(), "Échéance");
        if (a.getRessourcesHumaines() == null && a.getRessourcesMaterielles() == null && a.getRessourcesExternes() == null
                && a.getBudgetEstime() == null) {
            manquants.add("Au moins une ressource");
        }
        exiger(manquants, a.getCritereEfficacite(), "Critère d'efficacité");
        exiger(manquants, a.getMethodeVerification(), "Méthode de vérification");
        exiger(manquants, a.getDateVerificationPrevue(), "Date de vérification");
        exiger(manquants, a.getMoyensSurveillance(), "Moyens de surveillance");
        exiger(manquants, a.getFrequenceSuivi(), "Fréquence de suivi");
        return manquants;
    }

    /** Début ≤ échéance ≤ vérification : dates impossibles, refusées dès la saisie. */
    static void verifierLesDates(ActionEnjeu a) {
        if (apres(a.getDateDebutPrevue(), a.getDateEcheance())) {
            throw Saisie.refus("L'échéance de l'action ne peut pas précéder son début.");
        }
        if (apres(a.getDateEcheance(), a.getDateVerificationPrevue())) {
            throw Saisie.refus("La vérification de l'action ne peut pas précéder son échéance.");
        }
    }

    static LocalDate derniereVerification(List<ActionEnjeu> actions) {
        return actions.stream().map(ActionEnjeu::getDateVerificationPrevue).filter(Objects::nonNull)
                .max(Comparator.naturalOrder()).orElse(null);
    }

    private static boolean apres(LocalDate premiere, LocalDate seconde) {
        return premiere != null && seconde != null && premiere.isAfter(seconde);
    }

    private static void exiger(List<String> manquants, Object valeur, String libelle) {
        if (valeur == null) {
            manquants.add(libelle);
        }
    }
}
