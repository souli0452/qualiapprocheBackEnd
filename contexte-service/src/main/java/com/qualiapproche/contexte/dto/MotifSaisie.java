package com.qualiapproche.contexte.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/** Le motif d'un geste qui n'attend rien d'autre. */
public record MotifSaisie(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
        String motif) {
}
