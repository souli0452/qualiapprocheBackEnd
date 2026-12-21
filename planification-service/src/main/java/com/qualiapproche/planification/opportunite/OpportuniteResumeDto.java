package com.qualiapproche.planification.opportunite;

import com.qualiapproche.planification.risque.ValeurDto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** Une ligne du registre des opportunités et de l'onglet d'un processus. */
public record OpportuniteResumeDto(
        UUID id,
        String reference,
        String intitule,
        UUID processusId,
        String processusLibelle,
        ValeurDto statut,
        String porteurNom,
        Integer score,
        ValeurDto priorite,
        BigDecimal jauge,
        LocalDate dateReexamen) {
}
