package com.qualiapproche.planification.pilotage.indicateur;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;

/** L'arrêt du suivi d'un indicateur (UC-11). */
@Schema(description = "Arrêt du suivi d'un indicateur : son historique est conservé.")
public record DesactivationSaisie(
        @Schema(description = "Date d'arrêt ; vide, aujourd'hui. Les périodes qui commencent après sont retirées.")
        LocalDate dateArret,
        @Schema(description = "Motif, obligatoire.")
        String motif) {
}
