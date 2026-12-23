package com.qualiapproche.contexte.dto;

import com.qualiapproche.contexte.entities.Preuve;

import java.time.LocalDateTime;
import java.util.UUID;

/** Une preuve jointe ; son contenu se télécharge à part. */
public record PreuveDto(UUID id, String nom, String type, String deposeePar, LocalDateTime deposeeLe) {

    public static PreuveDto de(Preuve p) {
        return new PreuveDto(p.getId(), p.getNom(), p.getType(), p.getCurrentUserfullName(), p.getCreatedAt());
    }
}
