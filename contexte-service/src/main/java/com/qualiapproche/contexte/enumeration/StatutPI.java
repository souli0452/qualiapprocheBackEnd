package com.qualiapproche.contexte.enumeration;

import com.qualiapproche.contexte.dto.Libelle;

import java.util.Arrays;

public enum StatutPI implements Libelle {
    BROUILLON("Brouillon"),
    EN_ANALYSE("En analyse"),
    A_VALIDER("À valider"),
    PERTINENTE("Pertinente"),
    NON_PERTINENTE("Non pertinente"),
    A_REEXAMINER("À réexaminer"),
    REJETEE("Rejetée");

    private final String libelle;

    StatutPI(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }

    /** Le circuit a rendu sa décision : la fiche est qualifiée, elle se surveille et se réexamine. */
    public boolean qualifie() {
        return this == PERTINENTE || this == NON_PERTINENTE || this == A_REEXAMINER;
    }

    /** Le statut d'une fiche qualifiée, tel que sa pertinence le commande. */
    public static StatutPI selon(Pertinence pertinence) {
        return switch (pertinence) {
            case PERTINENTE -> PERTINENTE;
            case A_REEXAMINER -> A_REEXAMINER;
            case NON_PERTINENTE -> NON_PERTINENTE;
        };
    }

    public boolean modifiable() {
        return this != REJETEE;
    }

    /** Le statut que publie une étape, ou {@code null} si ce n'en est pas un. */
    public static StatutPI lire(String etat) {
        return etat == null ? null : Arrays.stream(values())
                .filter(s -> s.name().equalsIgnoreCase(etat.strip())).findFirst().orElse(null);
    }
}
