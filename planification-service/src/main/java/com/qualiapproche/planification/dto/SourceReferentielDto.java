package com.qualiapproche.planification.dto;

import com.qualiapproche.planification.enumeration.TypeReferentiel;

public record SourceReferentielDto(
        TypeReferentiel typeReferentiel,
        String source,
        long nombreLiensConserves) {
}
