package com.qualiapproche.contexte.enumeration;

import com.qualiapproche.contexte.dto.Libelle;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/** Tous les combien le responsable d'une action fait le point ; chaque point déclenche un rappel (RG-ENJ-166). */
public enum FrequenceSuivi implements Libelle {
    HEBDOMADAIRE("Hebdomadaire"),
    MENSUELLE("Mensuelle"),
    TRIMESTRIELLE("Trimestrielle");

    private final String libelle;

    FrequenceSuivi(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }

    /** Le dernier point de suivi échu à ce jour, compté depuis le début de l'action ; {@code null} s'il n'y en a pas encore. */
    public LocalDate dernierPoint(LocalDate debut, LocalDate jour) {
        if (debut == null || !debut.isBefore(jour)) {
            return null;
        }
        long nombre = switch (this) {
            case HEBDOMADAIRE -> ChronoUnit.WEEKS.between(debut, jour);
            case MENSUELLE -> ChronoUnit.MONTHS.between(debut, jour);
            case TRIMESTRIELLE -> ChronoUnit.MONTHS.between(debut, jour) / 3;
        };
        if (nombre == 0) {
            return null;
        }
        return switch (this) {
            case HEBDOMADAIRE -> debut.plusWeeks(nombre);
            case MENSUELLE -> debut.plusMonths(nombre);
            case TRIMESTRIELLE -> debut.plusMonths(nombre * 3);
        };
    }
}
