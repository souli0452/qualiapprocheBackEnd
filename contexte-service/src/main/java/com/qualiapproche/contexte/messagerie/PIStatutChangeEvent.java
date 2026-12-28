package com.qualiapproche.contexte.messagerie;

import com.qualiapproche.contexte.enumeration.StatutPI;

import java.util.UUID;

public record PIStatutChangeEvent(
        UUID piId,
        String reference,
        String denomination,
        StatutPI statut,
        UUID responsableId,
        String lien) {
}
