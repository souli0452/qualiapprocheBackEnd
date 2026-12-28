package com.qualiapproche.contexte.pip.dto;

import jakarta.validation.constraints.NotBlank;


/** L'arbitre n'est pas une saisie : c'est la personne connectée. */
public record ArbitrageSaisie(
        @NotBlank String decisionArbitrage) { }
