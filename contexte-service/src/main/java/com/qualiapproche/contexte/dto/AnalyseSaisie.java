package com.qualiapproche.contexte.dto;

import com.qualiapproche.contexte.enumeration.MethodeAnalyse;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;

/** @param methode ne se choisit qu'à la création : changer de grille viderait ses cases. */
public record AnalyseSaisie(
        @Schema(description = "Obligatoire à la création, ignorée ensuite.")
        MethodeAnalyse methode,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, maxLength = 200)
        String titre,
        @Schema(maxLength = 5000)
        String perimetre,
        @Schema(description = "Aujourd'hui si elle est absente ; jamais dans l'avenir.")
        LocalDate dateAnalyse,
        @Schema(maxLength = 5000)
        String participants) {
}
