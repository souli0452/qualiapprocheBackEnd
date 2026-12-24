package com.qualiapproche.contexte.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import com.qualiapproche.contexte.enumeration.ResultatEfficacite;

/** Ce que le responsable de l'enjeu a mesuré au critère du plan. */
public record EvaluationEfficaciteSaisie(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
        ResultatEfficacite resultat,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, maxLength = 100)
        String valeurMesuree,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, maxLength = 2000)
        String constat) {
}
