package com.qualiapproche.planification.dto;

import com.qualiapproche.planification.entities.ExigencePIRef;

import java.time.Instant;
import java.util.UUID;

public record ExigencePIRefDto(
        String idExterne,
        UUID partieInteresseeId,
        String libelle,
        Boolean satisfaite,
        String source,
        Instant synchroniseLe) {

    public static ExigencePIRefDto de(ExigencePIRef ref) {
        return new ExigencePIRefDto(ref.getIdExterne(), ref.getPartieInteresseeId(), ref.getLibelle(),
                ref.getSatisfaite(), ref.getSource(), ref.getSynchroniseLe());
    }
}
