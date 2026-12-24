package com.qualiapproche.contexte.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;

public record ReportRevueSaisie(
        @Schema(description = "Après la date actuelle, et d'une fréquence de revue au plus ; un seul report par cycle.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        LocalDate dateProchaineRevue,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, maxLength = 2000)
        String motif) {
}
