package com.qualiapproche.contexte.pip.dto;

import com.qualiapproche.contexte.pip.entities.CampagneRevue;
import com.qualiapproche.contexte.pip.enumeration.StatutCampagneRevue;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

public record CampagneRevueDto(
        UUID id,
        String reference,
        int annee,
        int cycle,
        LocalDate dateDebut,
        LocalDate dateFin,
        LocalDate dateClotureEffective,
        UUID responsableId,
        String partiesIds,
        int totalParties,
        int partiesRevues,
        StatutCampagneRevue statut,
        String observations,
        LocalDateTime createdAt) {

    public static CampagneRevueDto de(CampagneRevue c) {
        return new CampagneRevueDto(
                c.getId(), c.getReference(), c.getAnnee(), c.getCycle(),
                c.getDateDebut(), c.getDateFin(), c.getDateClotureEffective(),
                c.getResponsableId(), c.getPartiesIds(), c.getTotalParties(), c.getPartiesRevues(),
                c.getStatut(), c.getObservations(), c.getCreatedAt());
    }
}
