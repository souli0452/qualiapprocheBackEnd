package com.qualiapproche.contexte.pip.evaluation;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.util.List;

public record EvalPertinenceSaisie(
        @NotNull LocalDate dateEvaluation,
        @NotNull @Min(1) @Max(4) Integer noteInfluence,
        @NotNull @Min(1) @Max(4) Integer noteInteret,
        @NotNull List<NoteSaisie> notes,
        String observations) {}
