package com.qualiapproche.contexte.pip.enumeration;

public enum Pertinence implements Libelle {
    PERTINENTE("Pertinente"),
    A_REEXAMINER("À réexaminer"),
    NON_PERTINENTE("Non pertinente");

    private final String libelle;

    Pertinence(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }
}
