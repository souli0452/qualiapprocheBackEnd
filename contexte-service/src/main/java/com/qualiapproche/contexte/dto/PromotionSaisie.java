package com.qualiapproche.contexte.dto;

import com.qualiapproche.contexte.enumeration.SensInfluence;
import com.qualiapproche.contexte.enumeration.TypeEnjeu;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.UUID;

/**
 * Ce que l'utilisateur corrige à la proposition avant de créer l'enjeu ; tout est facultatif.
 *
 * @param justificationType  exigée si le type n'est pas celui que propose la case (RG-ENJ-032)
 */
public record PromotionSaisie(
        @Schema(description = "Le libellé du facteur s'il est absent.", minLength = 10, maxLength = 200)
        String intitule,
        @Schema(description = "Celle du facteur si elle est absente.", maxLength = 5000)
        String description,
        @Schema(description = "Celui que propose la case s'il est absent.")
        TypeEnjeu type,
        @Schema(description = "Obligatoire si le type s'écarte de celui proposé.")
        String justificationType,
        @Schema(description = "Proposée d'après la case si elle est absente.")
        UUID categorieId,
        @Schema(description = "Celui du facteur s'il est absent.")
        SensInfluence sens,
        @Schema(description = "Faux s'il est absent.")
        Boolean confidentiel,
        @Schema(description = "Identifiant de la personne.")
        String responsableId) {
}
