package com.qualiapproche.contexte.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.UUID;

public record ActionContributiveSaisie(
        @Schema(description = "L'action engagée d'un autre enjeu.", requiredMode = Schema.RequiredMode.REQUIRED)
        UUID actionId) {
}
