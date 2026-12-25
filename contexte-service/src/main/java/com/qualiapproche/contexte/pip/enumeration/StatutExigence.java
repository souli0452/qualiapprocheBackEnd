package com.qualiapproche.contexte.pip.enumeration;

public enum StatutExigence implements Libelle {
    A_ANALYSER("À analyser"),
    RETENUE("Retenue"),
    NON_TRAITEE("Non traitée"),
    NON_PERTINENTE("Non pertinente"),
    OBSOLETE("Obsolète");

    private final String libelle;

    StatutExigence(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }

    public boolean modifiable() {
        return this == A_ANALYSER;
    }
}
