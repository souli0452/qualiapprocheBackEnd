package com.qualiapproche.contexte.dto;

import com.qualiapproche.contexte.enumeration.NatureDuLien;
import com.qualiapproche.contexte.enumeration.TypeElementLie;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.UUID;

public record LienRisqueSaisie(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
        TypeElementLie type,
        @Schema(description = "Le risque ou l'opportunité.", requiredMode = Schema.RequiredMode.REQUIRED)
        UUID elementId,
        @Schema(description = "DECOULE_DE si elle est absente.")
        NatureDuLien nature,
        @Schema(maxLength = 1000)
        String justification) {
}
