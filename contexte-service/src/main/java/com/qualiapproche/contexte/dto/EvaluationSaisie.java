package com.qualiapproche.contexte.dto;

import com.qualiapproche.contexte.enumeration.NiveauPertinence;
import com.qualiapproche.contexte.enumeration.Priorite;
import com.qualiapproche.contexte.enumeration.TypeMethode;

import java.util.Map;

/**
 * L'évaluation d'un enjeu par son responsable.
 *
 * @param methode   absente, la méthode par défaut de l'organisme
 * @param notes     de 0 à 4, par code de critère ; pour la cotation pondérée seulement
 * @param priorite  celle retenue ; absente, celle que la cotation propose
 */
public record EvaluationSaisie(TypeMethode methode, Map<String, Integer> notes, NiveauPertinence decision, String justification,
                               String motifEcart, Priorite priorite, String motifPriorite) {
}
