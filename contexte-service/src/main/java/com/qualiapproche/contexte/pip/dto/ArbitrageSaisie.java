package com.qualiapproche.contexte.pip.dto;

import jakarta.validation.constraints.NotBlank;

import java.util.UUID;

public record ArbitrageSaisie(
        @NotBlank String decisionArbitrage,
        UUID arbitreId,
        String arbitreNom) { }
