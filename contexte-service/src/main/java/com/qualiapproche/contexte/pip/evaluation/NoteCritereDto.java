package com.qualiapproche.contexte.pip.evaluation;

import java.util.UUID;

public record NoteCritereDto(
        UUID id,
        UUID critereId,
        String critereCode,
        String critereLibelle,
        int poids,
        int note,
        String commentaire) {

    public static NoteCritereDto de(NoteCritere n) {
        return new NoteCritereDto(
                n.getId(), n.getCritereId(), n.getCritereCode(), n.getCritereLibelle(),
                n.getPoids(), n.getNote(), n.getCommentaire());
    }
}
