package com.qualiapproche.contexte.pip.dto;

import com.qualiapproche.contexte.pip.entities.ActionBrouillonPI;
import com.qualiapproche.contexte.pip.enumeration.Priorite;
import com.qualiapproche.contexte.pip.enumeration.StatutActionPI;
import com.qualiapproche.contexte.pip.enumeration.TypeActionPI;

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
        Priorite priorite,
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
