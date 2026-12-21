package com.qualiapproche.planification.lien;

public record SourceReferentielDto(
        TypeReferentiel typeReferentiel,
        String source,
        long nombreLiensConserves) {
}
