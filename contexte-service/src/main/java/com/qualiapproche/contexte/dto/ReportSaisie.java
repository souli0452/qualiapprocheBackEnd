package com.qualiapproche.contexte.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;

/** Le report d'une échéance, avec son motif. */
public record ReportSaisie(
        @Schema(description = "À venir, et après l'échéance actuelle ; deux reports au plus.", requiredMode = Schema.RequiredMode.REQUIRED)
        LocalDate dateEcheance,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, maxLength = 2000)
        String motif) {
}
