package com.qualiapproche.planification.surveillance;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.UUID;

public record AlerteDto(
        UUID id,
        NatureAlerte nature,
        TypeElementRO elementType,
        UUID elementId,
        String source,
        String detail,
        String responsableId,
        StatutAlerte statut,
        String classementMotif,
        Instant classeLe,
        String classePar,
        LocalDateTime creeLe) {

    public static AlerteDto de(AlerteSurveillance alerte) {
        return new AlerteDto(alerte.getId(), alerte.getNature(), alerte.getElementType(), alerte.getElementId(),
                alerte.getSource(), alerte.getDetail(), alerte.getResponsableId(), alerte.getStatut(),
                alerte.getClassementMotif(), alerte.getClasseLe(), alerte.getClassePar(), alerte.getCreatedAt());
    }
}
