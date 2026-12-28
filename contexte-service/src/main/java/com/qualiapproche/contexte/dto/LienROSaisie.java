package com.qualiapproche.contexte.dto;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record LienROSaisie(
        @NotNull UUID partieInteresseeId,
        @NotNull UUID risqueOpportuniteId,
        String typeRO,
        String descriptionLien) {
}
