package com.qualiapproche.contexte.dto;

import com.qualiapproche.contexte.entities.ActionBrouillonPI;
import com.qualiapproche.contexte.enumeration.NiveauPriorite;
import com.qualiapproche.contexte.enumeration.StatutActionPI;
import com.qualiapproche.contexte.enumeration.TypeActionPI;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

public record ActionBrouillonDto(
        UUID id,
        String reference,
        UUID partieInteresseeId,
        UUID exigenceId,
        TypeActionPI typeAction,
        String libelle,
        String description,
        UUID responsableId,
        LocalDate dateEcheance,
        NiveauPriorite priorite,
        StatutActionPI statut,
        UUID actionExterneId,
        String observations,
        LocalDateTime createdAt) {

    public static ActionBrouillonDto de(ActionBrouillonPI a) {
        return new ActionBrouillonDto(
                a.getId(), a.getReference(), a.getPartieInteresseeId(), a.getExigenceId(),
                a.getTypeAction(), a.getLibelle(), a.getDescription(), a.getResponsableId(),
                a.getDateEcheance(), a.getPriorite(), a.getStatut(), a.getActionExterneId(),
                a.getObservations(), a.getCreatedAt());
    }
}
