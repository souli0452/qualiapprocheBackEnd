package com.qualiapproche.contexte.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import com.qualiapproche.contexte.enumeration.NatureRepere;

public record RepereSaisie(
        @Schema(description = "Orientation stratégique ou résultat attendu du SMQ.")
        NatureRepere nature,
        @Schema(description = "Mis en majuscules.", requiredMode = Schema.RequiredMode.REQUIRED, maxLength = 20)
        String code,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, maxLength = 255)
        String libelle,
        @Schema(maxLength = 50)
        String horizon,
        Boolean actif,
        @Schema(description = "Rang dans les listes.")
        Integer ordre) {
}
