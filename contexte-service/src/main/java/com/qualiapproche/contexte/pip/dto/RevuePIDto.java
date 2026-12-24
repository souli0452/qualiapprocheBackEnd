package com.qualiapproche.contexte.pip.dto;

import com.qualiapproche.contexte.pip.entities.RevuePI;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

public record RevuePIDto(
        UUID id,
        String reference,
        UUID partieInteresseeId,
        String partieInteresseeDenomination,
        LocalDate dateRevue,
        LocalDate dateProchainerRevue,
        String objet,
        String contexte,
        String conclusions,
        boolean cloturee,
        LocalDate dateCloture,
        LocalDateTime createdAt) {

    public static RevuePIDto de(RevuePI r) {
        return new RevuePIDto(
                r.getId(), r.getReference(), r.getPartieInteresseeId(), r.getPartieInteresseeDenomination(),
                r.getDateRevue(), r.getDateProchainerRevue(), r.getObjet(), r.getContexte(),
                r.getConclusions(), r.isCloturee(), r.getDateCloture(), r.getCreatedAt());
    }
}
