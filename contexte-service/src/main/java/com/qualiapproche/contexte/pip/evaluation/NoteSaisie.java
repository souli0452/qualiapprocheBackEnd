package com.qualiapproche.contexte.pip.evaluation;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record NoteSaisie(
        @NotNull UUID critereId,
        @NotNull @Min(1) @Max(5) Integer note,
        String commentaire) {}
