package com.qualiapproche.contexte.pip.dto;

import com.qualiapproche.contexte.pip.entities.RevuePI;
import com.qualiapproche.contexte.pip.enumeration.DecisionRevue;
import com.qualiapproche.contexte.pip.enumeration.DeclencheurRevue;
import com.qualiapproche.contexte.pip.enumeration.Pertinence;

import java.math.BigDecimal;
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
        DeclencheurRevue declencheur,
        BigDecimal scorePrecedent,
        Pertinence pertinencePrecedente,
        String conclusions,
        DecisionRevue decision,
        BigDecimal scoreNouveau,
        Pertinence pertinenceNouvelle,
        boolean cloturee,
        LocalDate dateCloture,
        LocalDateTime createdAt) {

    public static RevuePIDto de(RevuePI r) {
        return new RevuePIDto(
                r.getId(), r.getReference(), r.getPartieInteresseeId(), r.getPartieInteresseeDenomination(),
                r.getDateRevue(), r.getDateProchainerRevue(), r.getObjet(), r.getContexte(),
                r.getDeclencheur(), r.getScorePrecedent(), r.getPertinencePrecedente(),
                r.getConclusions(), r.getDecision(), r.getScoreNouveau(), r.getPertinenceNouvelle(),
                r.isCloturee(), r.getDateCloture(), r.getCreatedAt());
    }
}
