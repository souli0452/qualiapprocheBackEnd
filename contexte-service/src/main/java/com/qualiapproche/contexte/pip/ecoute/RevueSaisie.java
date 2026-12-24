package com.qualiapproche.contexte.pip.ecoute;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.util.UUID;

public record RevueSaisie(
        @NotNull UUID partieInteresseeId,
        @NotNull LocalDate dateRevue,
        String objet,
        String contexte) {}
