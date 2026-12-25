package com.qualiapproche.contexte.pip.enumeration;

public enum DecisionRevue implements Libelle {
    MAINTENIR("Maintenir"),
    REVISER("Réviser"),
    SUSPENDRE("Suspendre"),
    ARCHIVER("Archiver");

    private final String libelle;

    DecisionRevue(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }
}
