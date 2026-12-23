package com.qualiapproche.contexte.dto;

import com.qualiapproche.contexte.entities.LigneDeJournal;
import com.qualiapproche.contexte.enumeration.ActionJournal;

import java.time.LocalDateTime;
import java.util.UUID;

/** Une ligne de l'onglet « Historique ». */
public record LigneDeJournalDto(UUID id, LocalDateTime date, String auteurId, String auteurNom, ActionJournal action,
                                String champ, String ancienneValeur, String nouvelleValeur) {

    public static LigneDeJournalDto de(LigneDeJournal l) {
        return new LigneDeJournalDto(l.getId(), l.getCreatedAt(), l.getCreatedById(), l.getCurrentUserfullName(),
                l.getAction(), l.getChamp(), l.getAncienneValeur(), l.getNouvelleValeur());
    }
}
