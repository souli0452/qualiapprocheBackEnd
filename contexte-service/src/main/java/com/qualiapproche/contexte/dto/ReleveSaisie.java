package com.qualiapproche.contexte.dto;

import com.qualiapproche.contexte.enumeration.Tendance;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;

/** @param changementSignificatif coché, une revue de l'enjeu s'ouvre aussitôt */
public record ReleveSaisie(
        @Schema(description = "Aujourd'hui si elle est absente ; jamais dans l'avenir.")
        LocalDate dateReleve,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, maxLength = 2000)
        String constat,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
        Tendance tendance,
        @Schema(maxLength = 500)
        String sources,
        boolean changementSignificatif) {
}
