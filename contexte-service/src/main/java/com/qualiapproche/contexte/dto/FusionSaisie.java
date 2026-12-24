package com.qualiapproche.contexte.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.UUID;

/** @param enjeuId l'enjeu qui demeure et reçoit les liens */
public record FusionSaisie(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
        UUID enjeuId) {
}
