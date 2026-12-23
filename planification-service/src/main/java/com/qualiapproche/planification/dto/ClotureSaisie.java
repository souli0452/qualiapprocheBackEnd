package com.qualiapproche.planification.dto;

import com.qualiapproche.planification.enumeration.MotifFin;
import io.swagger.v3.oas.annotations.media.Schema;

/** Clore une habilitation : pourquoi. */
@Schema(description = "Clôture d'une habilitation.")
public record ClotureSaisie(
        @Schema(description = "DEPART, ERREUR ou AUTRE ; REMPLACEMENT est posé par le remplacement du pilote.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        MotifFin motif) {
}
