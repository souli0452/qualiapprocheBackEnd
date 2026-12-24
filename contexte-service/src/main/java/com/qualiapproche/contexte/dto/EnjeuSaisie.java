package com.qualiapproche.contexte.dto;

import com.qualiapproche.contexte.enumeration.Horizon;
import com.qualiapproche.contexte.enumeration.OrigineEnjeu;
import com.qualiapproche.contexte.enumeration.SensInfluence;
import com.qualiapproche.contexte.enumeration.Tendance;
import com.qualiapproche.contexte.enumeration.TypeEnjeu;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;

/**
 * La fiche telle que l'écran l'envoie, entière : un champ absent est vidé.
 *
 * @param entiteIds  les entités concernées ; aucune : l'organisme entier
 * @param repereIds  orientations stratégiques et résultats attendus confondus
 */
public record EnjeuSaisie(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minLength = 10, maxLength = 200, example = "Obligation de facturation électronique")
        String intitule,
        @Schema(description = "Exigé pour soumettre.", maxLength = 5000)
        String description,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
        TypeEnjeu type,
        @Schema(description = "Du même type que l'enjeu. Exigé pour soumettre.")
        UUID categorieId,
        @Schema(description = "Rattachée à la catégorie choisie.")
        UUID sousCategorieId,
        @Schema(description = "Nature de l'influence. Exigé pour soumettre.")
        SensInfluence sens,
        @Schema(description = "Exigé pour soumettre.")
        OrigineEnjeu origine,
        @Schema(description = "Exigée pour soumettre si l'origine est AUTRE.", maxLength = 255)
        String originePrecision,
        @Schema(description = "Aujourd'hui si elle est absente ; jamais dans l'avenir.")
        LocalDate dateIdentification,
        Horizon horizon,
        @Schema(description = "En hausse, elle peut relever la priorité proposée.")
        Tendance tendance,
        @Schema(description = "Oui ou non, sans valeur par défaut. Exigé pour soumettre.")
        Boolean lieClimat,
        @Schema(description = "Exigée pour soumettre si l'enjeu est lié au climat.", maxLength = 2000)
        String lieClimatExplication,
        @Schema(description = "Faux s'il est absent.")
        Boolean confidentiel,
        @Schema(description = "Exigé, si l'enjeu est pertinent, pour proposer à la validation.", maxLength = 2000)
        String influence,
        @Schema(description = "Les entités concernées ; à la création, l'organisme entier si rien n'est précisé. Exigé pour soumettre.")
        Set<UUID> entiteIds,
        @Schema(description = "Exigé, si l'enjeu est pertinent, pour proposer à la validation.")
        Set<UUID> processusIds,
        @Schema(description = "Orientations stratégiques et résultats attendus confondus. Exigé, si l'enjeu est pertinent, pour "
                + "proposer à la validation.")
        Set<UUID> repereIds,
        @Schema(description = "Identifiant de la personne. Exigé pour soumettre.")
        String responsableId,
        @Schema(description = "Identifiant de la personne. Exigé, si l'enjeu est pertinent, pour proposer à la validation.")
        String surveillantId,
        @Schema(description = "Exigé, si l'enjeu est pertinent, pour proposer à la validation.", maxLength = 2000)
        String modalitesSurveillance,
        @Schema(description = "1, 3, 6, 12 ou 24. Exigé, si l'enjeu est pertinent, pour proposer à la validation.", example = "12")
        Integer frequenceMois) {
}
