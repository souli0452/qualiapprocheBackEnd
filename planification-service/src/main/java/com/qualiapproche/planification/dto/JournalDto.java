package com.qualiapproche.planification.dto;

import com.qualiapproche.planification.entities.JournalPilotage;
import com.qualiapproche.planification.enumeration.ActionJournal;

import java.time.LocalDateTime;
import java.util.UUID;

/** Une ligne de la page « Historique des modifications ». */
public record JournalDto(UUID id, LocalDateTime date, String auteurId, String auteurNom, String entiteType,
                         UUID entiteId, String entiteCode, ActionJournal action, String champ,
                         String ancienneValeur, String nouvelleValeur) {

    public static JournalDto de(JournalPilotage l) {
        return new JournalDto(l.getId(), l.getCreatedAt(), l.getCreatedById(), l.getCurrentUserfullName(),
                l.getEntiteType(), l.getEntiteId(), l.getEntiteCode(), l.getAction(), l.getChamp(),
                l.getAncienneValeur(), l.getNouvelleValeur());
    }
}
