package com.qualiapproche.contexte.dto;

import com.qualiapproche.contexte.entities.PartieInteressee;
import com.qualiapproche.contexte.enumeration.NaturePI;
import com.qualiapproche.contexte.enumeration.Pertinence;
import com.qualiapproche.contexte.enumeration.StatutPI;

import java.math.BigDecimal;
import java.util.UUID;

public record PartieInteresseeResumeDto(
        UUID id,
        String reference,
        String denomination,
        String acronyme,
        NaturePI nature,
        StatutPI statut,
        Pertinence pertinence,
        BigDecimal score) {

    public static PartieInteresseeResumeDto de(PartieInteressee pi) {
        return new PartieInteresseeResumeDto(
                pi.getId(), pi.getReference(), pi.getDenomination(), pi.getAcronyme(),
                pi.getNature(), pi.getStatut(), pi.getPertinence(), pi.getScore());
    }
}
