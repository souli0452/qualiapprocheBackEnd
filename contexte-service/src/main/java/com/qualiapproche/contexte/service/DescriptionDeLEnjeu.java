package com.qualiapproche.contexte.service;

import com.qualiapproche.contexte.entities.Enjeu;
import com.qualiapproche.contexte.entities.PlanTraitement;
import com.qualiapproche.contexte.entities.Revue;
import com.qualiapproche.contexte.entities.StructureConcernee;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Ce que les courriels du circuit disent d'un enjeu. Les noms sont ceux des variables de modèle du
 * moteur ; ceux en {@code Id} répondent aux désignations du circuit ({@code @DECLARANT}, {@code @RESPONSABLE}).
 */
final class DescriptionDeLEnjeu {

    private DescriptionDeLEnjeu() {
    }

    static Map<String, String> de(Enjeu e, String categorie, List<String> casDArbitrage, EtatDuTraitement traitement,
                                  Revue revue) {
        Map<String, String> valeurs = new LinkedHashMap<>();
        valeurs.put("reference", e.getReference());
        valeurs.put("intitule", e.getIntitule());
        valeurs.put("typeEnjeu", e.getType().libelle());
        valeurs.put("categorie", categorie);
        valeurs.put("processus", e.getProcessus().stream().map(StructureConcernee::libelle).filter(Objects::nonNull)
                .sorted().collect(Collectors.joining(", ")));
        valeurs.put("pertinence", e.getNiveauPertinence() == null ? null : e.getNiveauPertinence().libelle());
        valeurs.put("justification", e.getJustification());
        valeurs.put("priorite", e.getPriorite() == null ? null : e.getPriorite().libelle());
        valeurs.put("motifArbitrage", String.join(", ", casDArbitrage));
        PlanTraitement plan = traitement.plan();
        if (plan != null) {
            valeurs.put("strategie", plan.getStrategie().libelle());
            valeurs.put("objectif", plan.getObjectif());
            valeurs.put("critereEfficacite", plan.getCritereEfficacite());
            valeurs.put("nombreActions", traitement.retenues().isEmpty() ? null : String.valueOf(traitement.retenues().size()));
        }
        valeurs.put("resultatEfficacite", traitement.evaluation() == null ? null : traitement.evaluation().getResultat().libelle());
        // La date de revue n'est fixée qu'après la décision que le courriel annonce : le moteur la déduit.
        valeurs.put("moisAvantRevue", e.getFrequenceMois() == null ? null : e.getFrequenceMois().toString());
        valeurs.put("suite", revue == null || revue.getDecision() == null ? null : revue.getDecision().libelle());
        valeurs.put("createur", e.getCurrentUserfullName());
        valeurs.put("responsable", e.getResponsableNom());
        valeurs.put("declarantId", e.getCreatedById());
        valeurs.put("responsableId", e.getResponsableId());
        valeurs.put("surveillantId", e.getSurveillantId());
        valeurs.values().removeIf(v -> v == null || v.isBlank());
        return valeurs;
    }
}
