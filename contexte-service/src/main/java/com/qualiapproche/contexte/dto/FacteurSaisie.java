package com.qualiapproche.contexte.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import com.qualiapproche.contexte.enumeration.Dimension;
import com.qualiapproche.contexte.enumeration.Horizon;
import com.qualiapproche.contexte.enumeration.SensInfluence;

public record FacteurSaisie(
        @Schema(description = "Une case de la grille de l'analyse : SWOT ou PESTEL.", requiredMode = Schema.RequiredMode.REQUIRED)
        Dimension dimension,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, maxLength = 200)
        String libelle,
        @Schema(maxLength = 5000)
        String description,
        @Schema(description = "Celui de la case si rien n'est précisé.")
        SensInfluence sens,
        Horizon horizon,
        @Schema(description = "Importance.", minimum = "1", maximum = "3")
        Integer niveau) {
}
