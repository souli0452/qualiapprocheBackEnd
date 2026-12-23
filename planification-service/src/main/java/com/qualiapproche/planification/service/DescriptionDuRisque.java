package com.qualiapproche.planification.service;

import com.qualiapproche.planification.dto.Evaluation;
import com.qualiapproche.planification.entities.ReglagesRisques;
import com.qualiapproche.planification.entities.Risque;
import com.qualiapproche.planification.enumeration.NiveauCriticite;
import com.qualiapproche.planification.enumeration.TypeCotation;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Ce que les courriels du circuit disent d'un risque, et les personnes qu'ils peuvent prévenir. Les
 * noms sont ceux des variables de modèle ({@code RemplissageDuContenu.VARIABLES} du moteur) ; ceux
 * en {@code Id} répondent aux désignations du circuit ({@code @PILOTE}, {@code @DECLARANT}).
 */
final class DescriptionDuRisque {

    private DescriptionDuRisque() {
    }

    static Map<String, String> de(Risque r, ReglagesRisques seuils) {
        Map<String, String> valeurs = new LinkedHashMap<>();
        valeurs.put("reference", r.getReference());
        valeurs.put("intitule", r.getIntitule());
        valeurs.put("processus", r.getProcessusLibelle());
        valeurs.put("categorie", r.getCategorie());
        Evaluation courante = seuils.evaluer(r.coteCourante());
        valeurs.put("niveauCriticite", courante == null ? null : courante.niveau().libelle());
        valeurs.put("criticiteActuelle", lisible(courante));
        valeurs.put("criticiteCible", lisible(seuils.evaluer(r.cote(TypeCotation.CIBLE))));
        valeurs.put("optionTraitement", r.getOptionTraitement() == null ? null : r.getOptionTraitement().libelle());
        // La date de revue n'est fixée qu'après la décision que le courriel annonce : le moteur la déduit.
        NiveauCriticite niveau = courante == null ? NiveauCriticite.FAIBLE : courante.niveau();
        valeurs.put("moisAvantRevue", String.valueOf(seuils.revueMois(niveau)));
        valeurs.put("createur", r.getCurrentUserfullName());
        valeurs.put("responsable", r.getResponsableNom());
        valeurs.put("pilote", r.getPiloteNom());
        valeurs.put("declarantId", r.getCreatedById());
        valeurs.put("responsableId", r.getResponsableId());
        valeurs.put("piloteId", r.getPiloteId());
        valeurs.values().removeIf(v -> v == null || v.isBlank());
        return valeurs;
    }

    private static String lisible(Evaluation evaluation) {
        return evaluation == null ? null : evaluation.score() + " (" + evaluation.niveau().libelle() + ")";
    }
}
