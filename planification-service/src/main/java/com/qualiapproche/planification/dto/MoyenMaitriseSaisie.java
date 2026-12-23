package com.qualiapproche.planification.dto;

import com.qualiapproche.planification.enumeration.EfficaciteMoyen;
import com.qualiapproche.planification.enumeration.TypeMoyenMaitrise;
import io.swagger.v3.oas.annotations.media.Schema;

/** Un moyen de maîtrise, saisi ou modifié. */
@Schema(description = "Moyen de maîtrise existant d'un risque.")
public record MoyenMaitriseSaisie(
        @Schema(example = "Double validation des commandes fournisseurs") String intitule,
        @Schema(description = "PREVENTION, PROTECTION ou DETECTION.") TypeMoyenMaitrise type,
        @Schema(description = "Vide : non évaluée.") EfficaciteMoyen efficacite,
        @Schema(example = "PR-ACH-03") String documentReference,
        String description) {
}
