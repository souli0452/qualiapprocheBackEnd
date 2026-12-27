package com.qualiapproche.contexte.pip.enumeration;

import java.util.Arrays;

public enum StatutPI implements Libelle {
    BROUILLON("Brouillon"),
    EN_ANALYSE("En analyse"),
    A_VALIDER("À valider"),
    EN_TRAITEMENT("En traitement"),
    A_VERIFIER("À vérifier"),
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

    public boolean modifiable() {
        return this != REJETEE;
    }

    /** Le statut que publie une étape, ou {@code null} si ce n'en est pas un (L6). */
    public static StatutPI lire(String etat) {
        return etat == null ? null : Arrays.stream(values())
                .filter(s -> s.name().equalsIgnoreCase(etat.strip())).findFirst().orElse(null);
    }
}
