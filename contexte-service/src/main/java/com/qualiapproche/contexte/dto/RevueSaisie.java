package com.qualiapproche.contexte.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import com.qualiapproche.contexte.enumeration.DecisionDeRevue;

/** Ce que le responsable conclut du réexamen. */
public record RevueSaisie(
        @Schema(description = "Exigée pour soumettre la revue.", maxLength = 2000)
        String evolution,
        @Schema(description = "Exigée pour soumettre la revue.")
        DecisionDeRevue decision,
        @Schema(description = "Exigé si la pertinence change, ou pour archiver.", maxLength = 2000)
        String motif) {
}
