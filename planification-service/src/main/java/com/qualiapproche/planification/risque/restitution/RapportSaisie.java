package com.qualiapproche.planification.risque.restitution;

import com.qualiapproche.planification.risque.FiltreRisques;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;

/** La demande d'un rapport : lequel, sous quel format, avec quels filtres et sur quelle période. */
@Schema(description = "Demande d'édition d'un rapport du module Risques.")
public record RapportSaisie(
        TypeRapport rapport,
        @Schema(description = "PDF, WORD ou EXCEL ; ignoré pour l'aperçu.") FormatRapport format,
        @Schema(description = "Les filtres du registre ; vide, tout le registre.") FiltreRisques filtres,
        @Schema(description = "Début de la période (évolution, revue de direction) ; vide, un an avant la fin.") LocalDate du,
        @Schema(description = "Fin de la période ; vide, aujourd'hui.") LocalDate au) {
}
