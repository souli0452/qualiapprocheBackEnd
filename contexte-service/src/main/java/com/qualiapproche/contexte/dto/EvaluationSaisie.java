package com.qualiapproche.contexte.dto;

import com.qualiapproche.contexte.enumeration.NiveauPertinence;
import com.qualiapproche.contexte.enumeration.Priorite;
import com.qualiapproche.contexte.enumeration.TypeMethode;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.Map;

/**
 * L'évaluation d'un enjeu par son responsable.
 *
 * @param methode   absente, la méthode par défaut de l'organisme
 * @param notes     de 0 à 4, par code de critère ; pour la cotation pondérée seulement
 * @param priorite  celle retenue ; absente, celle que la cotation propose
 */
public record EvaluationSaisie(
        @Schema(description = "Celle de l'organisme si elle est absente.")
        TypeMethode methode,
        @Schema(description = "Pour la cotation pondérée : une note de 0 à 4 par code de critère, tous notés.")
        Map<String, Integer> notes,
        @Schema(description = "La cotation propose, elle ne décide pas.", requiredMode = Schema.RequiredMode.REQUIRED)
        NiveauPertinence decision,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minLength = 30, maxLength = 2000)
        String justification,
        @Schema(description = "Obligatoire si la décision contredit le résultat proposé.", maxLength = 2000)
        String motifEcart,
        @Schema(description = "Celle que la cotation propose si elle est absente ; à choisir sans cotation.")
        Priorite priorite,
        @Schema(description = "Obligatoire si la priorité s'écarte de celle proposée.", maxLength = 2000)
        String motifPriorite) {
}
