package com.qualiapproche.contexte.pip.event;

import com.qualiapproche.contexte.pip.enumeration.StatutPI;

import java.util.UUID;

public record PIStatutChangeEvent(
        UUID piId,
        String reference,
        String denomination,
        StatutPI statut,
        UUID responsableId,
        String lien) {
}
