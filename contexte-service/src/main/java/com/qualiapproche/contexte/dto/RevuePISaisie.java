package com.qualiapproche.contexte.dto;

import com.qualiapproche.contexte.enumeration.DeclencheurRevue;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.util.UUID;

public record RevuePISaisie(
        @NotNull UUID partieInteresseeId,
        @NotNull LocalDate dateRevue,
        String objet,
        String contexte,
        DeclencheurRevue declencheur) { }
