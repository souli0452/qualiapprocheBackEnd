package com.qualiapproche.contexte.pip.traitement;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.UUID;

public record ConflitSaisie(
        @NotNull UUID partieInteresseeId,
        @NotBlank @Size(max = 300) String objet,
        String description,
        @NotNull LocalDate dateSignalement,
        boolean arbitrageDirectionRequis,
        String observations) {}
