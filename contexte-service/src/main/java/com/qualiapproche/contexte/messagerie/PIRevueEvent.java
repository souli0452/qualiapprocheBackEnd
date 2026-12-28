package com.qualiapproche.contexte.messagerie;

import java.time.LocalDate;
import java.util.UUID;

public record PIRevueEvent(
        UUID piId,
        String reference,
        String denomination,
        LocalDate dateRevuePrevue,
        UUID responsableId,
        String lien) {
}
