package com.qualiapproche.planification.dto;

import com.qualiapproche.planification.entities.AlerteSurveillance;
import com.qualiapproche.planification.enumeration.NatureAlerte;
import com.qualiapproche.planification.enumeration.StatutAlerteSurveillance;
import com.qualiapproche.planification.enumeration.TypeElementRO;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.UUID;

public record AlerteSurveillanceDto(
        UUID id,
        NatureAlerte nature,
        TypeElementRO elementType,
        UUID elementId,
        String source,
        String detail,
        String responsableId,
        StatutAlerteSurveillance statut,
        String classementMotif,
        Instant classeLe,
        String classePar,
        LocalDateTime creeLe) {

    public static AlerteSurveillanceDto de(AlerteSurveillance alerte) {
        return new AlerteSurveillanceDto(alerte.getId(), alerte.getNature(), alerte.getElementType(), alerte.getElementId(),
                alerte.getSource(), alerte.getDetail(), alerte.getResponsableId(), alerte.getStatut(),
                alerte.getClassementMotif(), alerte.getClasseLe(), alerte.getClassePar(), alerte.getCreatedAt());
    }
}
