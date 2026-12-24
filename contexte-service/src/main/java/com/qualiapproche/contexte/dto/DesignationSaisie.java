package com.qualiapproche.contexte.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.UUID;

/** La personne à qui confier une action. */
public record DesignationSaisie(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
        UUID responsableId) {
}
