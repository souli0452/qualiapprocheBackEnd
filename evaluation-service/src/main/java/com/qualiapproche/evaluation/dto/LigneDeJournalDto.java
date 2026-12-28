package com.qualiapproche.evaluation.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.qualiapproche.evaluation.entities.LigneDeJournal;
import com.qualiapproche.evaluation.enumeration.ActionJournal;

import java.time.LocalDateTime;

import static com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL;

/** Une ligne de l'historique ; le valideur est l'auteur d'une ligne {@code VALIDATION}. */
@JsonInclude(NON_NULL)
public record LigneDeJournalDto(LocalDateTime date, String auteur, String objet, ActionJournal action, String champ,
                                String ancienneValeur, String nouvelleValeur, String motif) {

    public static LigneDeJournalDto de(LigneDeJournal l) {
        return new LigneDeJournalDto(l.getCreatedAt(), l.getCurrentUserfullName(), l.getObjet(), l.getAction(),
                l.getChamp(), l.getAncienneValeur(), l.getNouvelleValeur(), l.getMotif());
    }
}
