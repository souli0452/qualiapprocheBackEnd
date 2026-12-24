package com.qualiapproche.contexte.service;

import com.qualiapproche.contexte.entities.ConfigurationEnjeux;
import com.qualiapproche.contexte.entities.Enjeu;
import com.qualiapproche.contexte.enumeration.NiveauPertinence;
import com.qualiapproche.contexte.enumeration.OrigineEnjeu;
import com.qualiapproche.contexte.enumeration.Priorite;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/** Ce qu'il manque à une fiche pour avancer, et ce qui la mènera devant la direction. */
final class ControleDeLaFiche {

    private ControleDeLaFiche() {
    }

    /** Les champs exigés pour soumettre (RG-ENJ-010). */
    static List<String> manquantsPourSoumettre(Enjeu e) {
        List<String> manquants = new ArrayList<>();
        exiger(manquants, e.getDescription(), "Description");
        exiger(manquants, e.getCategorieId(), "Catégorie");
        exiger(manquants, e.getSens(), "Nature de l'influence");
        exiger(manquants, e.getOrigine(), "Origine");
        if (e.getOrigine() == OrigineEnjeu.AUTRE) {
            exiger(manquants, e.getOriginePrecision(), "Précision de l'origine");
        }
        exiger(manquants, e.getEntites(), "Entité concernée");
        exiger(manquants, e.getLieClimat(), "Lien avec les changements climatiques");
        if (Boolean.TRUE.equals(e.getLieClimat())) {
            exiger(manquants, e.getLieClimatExplication(), "Explication du lien avec les changements climatiques");
        }
        exiger(manquants, e.getResponsableId(), "Responsable de l'enjeu");
        return manquants;
    }

    /** Les champs exigés pour proposer à la validation (RG-ENJ-011, 021), plan de traitement compris. */
    static List<String> manquantsPourValider(Enjeu e, EtatDuTraitement traitement) {
        List<String> manquants = manquantsHorsPlan(e);
        if (e.getNiveauPertinence() == NiveauPertinence.PERTINENT) {
            manquants.addAll(ControleDuPlan.manquants(e, traitement));
        }
        return manquants;
    }

    /** Les mêmes, plan de traitement mis à part : une revue ne le remet pas toujours en cause. */
    static List<String> manquantsHorsPlan(Enjeu e) {
        List<String> manquants = manquantsPourSoumettre(e);
        exiger(manquants, e.getNiveauPertinence(), "Décision de pertinence justifiée");
        if (e.getNiveauPertinence() == NiveauPertinence.PERTINENT) {
            exiger(manquants, e.getInfluence(), "Influence potentielle sur l'organisme");
            exiger(manquants, e.getProcessus(), "Processus concerné");
            exiger(manquants, e.getReperes(), "Orientation stratégique ou résultat attendu");
            exiger(manquants, e.getSurveillantId(), "Responsable de surveillance");
            exiger(manquants, e.getModalitesSurveillance(), "Modalités de surveillance");
            exiger(manquants, e.getFrequenceMois(), "Fréquence de réévaluation");
        }
        return manquants;
    }

    /** Les cas qui amènent l'enjeu devant la direction, parmi ceux que l'organisme a retenus (RG-ENJ-046). */
    static List<String> casDArbitrage(Enjeu e, ConfigurationEnjeux reglages, EtatDuTraitement traitement) {
        List<String> cas = new ArrayList<>();
        if (reglages.isArbitrageHaute() && e.getPriorite() == Priorite.HAUTE) {
            cas.add("Priorité haute");
        }
        if (reglages.isArbitrageConfidentiel() && e.isConfidentiel()) {
            cas.add("Enjeu confidentiel");
        }
        if (reglages.isArbitrageClimat() && Boolean.TRUE.equals(e.getLieClimat())) {
            cas.add("Lien avec les changements climatiques");
        }
        if (traitement.aTraiter(e) && traitement.budgetEstime().compareTo(reglages.getSeuilBudgetArbitrage()) > 0) {
            cas.add("Budget du plan supérieur au seuil");
        }
        return cas;
    }

    private static void exiger(List<String> manquants, Object valeur, String libelle) {
        if (valeur == null || valeur instanceof Collection<?> liste && liste.isEmpty()) {
            manquants.add(libelle);
        }
    }
}
