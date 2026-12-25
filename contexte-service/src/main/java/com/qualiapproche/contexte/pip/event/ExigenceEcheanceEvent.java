package com.qualiapproche.contexte.pip.event;

import java.time.LocalDate;
import java.util.UUID;

public record ExigenceEcheanceEvent(
        UUID exigenceId,
        String reference,
        String libelle,
        String piDenomination,
        LocalDate dateEcheance,
        UUID responsableId,
        long joursRestants,
        String lien) {
}
