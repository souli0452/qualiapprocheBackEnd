package com.qualiapproche.contexte.dto;

import java.time.LocalDate;

/** Le report d'une échéance, avec son motif. */
public record ReportSaisie(LocalDate dateEcheance, String motif) {
}
