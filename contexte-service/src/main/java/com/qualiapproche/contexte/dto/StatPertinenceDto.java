package com.qualiapproche.contexte.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record StatPertinenceDto(
        UUID piId,
        String piNom,
        BigDecimal scoreDernier,
        String pertinence,
        LocalDate derniereRevue
) { }
