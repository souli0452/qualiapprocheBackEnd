package com.qualiapproche.contexte.messagerie;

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
