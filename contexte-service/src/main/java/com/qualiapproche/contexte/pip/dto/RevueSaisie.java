package com.qualiapproche.contexte.pip.dto;

import com.qualiapproche.contexte.pip.enumeration.DeclencheurRevue;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.util.UUID;

public record RevueSaisie(
        @NotNull UUID partieInteresseeId,
        @NotNull LocalDate dateRevue,
        String objet,
        String contexte,
        DeclencheurRevue declencheur) { }
