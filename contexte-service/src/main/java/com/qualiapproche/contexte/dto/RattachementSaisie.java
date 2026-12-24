package com.qualiapproche.contexte.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.UUID;

public record RattachementSaisie(
        @Schema(description = "L'enjeu en traitement qui reçoit l'action.", requiredMode = Schema.RequiredMode.REQUIRED)
        UUID enjeuId) {
}
