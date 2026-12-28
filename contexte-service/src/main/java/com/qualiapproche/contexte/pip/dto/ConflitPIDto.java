package com.qualiapproche.contexte.pip.dto;

import com.qualiapproche.contexte.pip.entities.ConflitPI;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

public record ConflitPIDto(
        UUID id,
        String reference,
        UUID partieInteresseeId,
        String partieInteresseeDenomination,
        String objet,
        String description,
        LocalDate dateSignalement,
        boolean arbitrageDirectionRequis,
        String decisionArbitrage,
        UUID arbitreId,
        String arbitreNom,
        LocalDate dateArbitrage,
        boolean cloture,
        LocalDate dateCloture,
        String observations,
        LocalDateTime createdAt) {

    public static ConflitPIDto de(ConflitPI c) {
        return new ConflitPIDto(
                c.getId(), c.getReference(), c.getPartieInteresseeId(), c.getPartieInteresseeDenomination(),
                c.getObjet(), c.getDescription(), c.getDateSignalement(), c.isArbitrageDirectionRequis(),
                c.getDecisionArbitrage(), c.getArbitreId(), c.getArbitreNom(), c.getDateArbitrage(),
                c.isCloture(), c.getDateCloture(), c.getObservations(), c.getCreatedAt());
    }
}
