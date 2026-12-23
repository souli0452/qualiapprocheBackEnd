package com.qualiapproche.planification.dto;

import com.qualiapproche.planification.entities.PieceDAction;
import com.qualiapproche.planification.entities.PieceJustificative;

import java.time.LocalDateTime;
import java.util.UUID;

/** Une pièce justificative, sans son contenu : il se télécharge à part. */
public record PieceDto(UUID id, String nom, String type, LocalDateTime dateDepot, String deposeePar) {

    public static PieceDto de(PieceJustificative p) {
        return new PieceDto(p.getId(), p.getNom(), p.getType(), p.getCreatedAt(), p.getCurrentUserfullName());
    }

    public static PieceDto de(PieceDAction p) {
        return new PieceDto(p.getId(), p.getNom(), p.getType(), p.getCreatedAt(), p.getCurrentUserfullName());
    }
}
