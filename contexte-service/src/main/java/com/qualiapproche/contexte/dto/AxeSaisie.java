package com.qualiapproche.contexte.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import com.qualiapproche.contexte.enumeration.AxeClimat;
import com.qualiapproche.contexte.enumeration.ConclusionAxe;

public record AxeSaisie(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
        AxeClimat axe,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
        ConclusionAxe conclusion,
        @Schema(maxLength = 1000)
        String commentaire) {
}
