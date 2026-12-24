package com.qualiapproche.contexte.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record VueSaisie(
        @Schema(description = "Unique parmi mes vues.", requiredMode = Schema.RequiredMode.REQUIRED, maxLength = 80)
        String nom,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
        FiltreEnjeux filtres) {
}
