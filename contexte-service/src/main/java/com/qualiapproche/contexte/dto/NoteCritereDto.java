package com.qualiapproche.contexte.dto;

import com.qualiapproche.contexte.entities.NoteCriterePI;

import java.util.UUID;

public record NoteCritereDto(
        UUID id,
        UUID critereId,
        String critereCode,
        String critereLibelle,
        int poids,
        int note,
        String commentaire) {

    public static NoteCritereDto de(NoteCriterePI n) {
        return new NoteCritereDto(
                n.getId(), n.getCritereId(), n.getCritereCode(), n.getCritereLibelle(),
                n.getPoids(), n.getNote(), n.getCommentaire());
    }
}
