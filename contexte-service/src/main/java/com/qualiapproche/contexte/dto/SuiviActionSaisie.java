package com.qualiapproche.contexte.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

/** Le point de suivi du responsable d'une action. */
public record SuiviActionSaisie(
        @Schema(description = "En pourcentage ; inchangé s'il est absent.", minimum = "0", maximum = "100")
        Integer avancement,
        @Schema(description = "En FCFA ; inchangé s'il est absent.", minimum = "0")
        BigDecimal budgetConsomme) {
}
