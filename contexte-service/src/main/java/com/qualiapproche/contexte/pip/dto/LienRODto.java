package com.qualiapproche.contexte.pip.dto;

import com.qualiapproche.contexte.pip.entities.LienRO;

import java.util.UUID;

public record LienRODto(
        UUID id,
        UUID partieInteresseeId,
        UUID risqueOpportuniteId,
        String typeRO,
        String descriptionLien,
        boolean actif) {

    public static LienRODto de(LienRO l) {
        return new LienRODto(
                l.getId(), l.getPartieInteresseeId(), l.getRisqueOpportuniteId(),
                l.getTypeRO(), l.getDescriptionLien(), l.isActif());
    }
}
