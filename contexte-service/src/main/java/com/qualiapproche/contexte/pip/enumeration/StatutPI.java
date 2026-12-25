package com.qualiapproche.contexte.pip.enumeration;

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
}
