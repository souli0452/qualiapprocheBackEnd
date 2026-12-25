package com.qualiapproche.contexte.pip.event;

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
