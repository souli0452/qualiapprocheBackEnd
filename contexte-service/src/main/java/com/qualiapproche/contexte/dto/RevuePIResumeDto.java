package com.qualiapproche.contexte.dto;

import com.qualiapproche.contexte.entities.RevuePI;
import com.qualiapproche.contexte.enumeration.DeclencheurRevue;

import java.time.LocalDate;
import java.util.UUID;

public record RevuePIResumeDto(
        UUID id,
        String reference,
        UUID partieInteresseeId,
        String partieInteresseeDenomination,
        LocalDate dateRevue,
        DeclencheurRevue declencheur,
        boolean cloturee) {

    public static RevuePIResumeDto de(RevuePI r) {
        return new RevuePIResumeDto(
                r.getId(), r.getReference(), r.getPartieInteresseeId(),
                r.getPartieInteresseeDenomination(), r.getDateRevue(), r.getDeclencheur(), r.isCloturee());
    }
}
