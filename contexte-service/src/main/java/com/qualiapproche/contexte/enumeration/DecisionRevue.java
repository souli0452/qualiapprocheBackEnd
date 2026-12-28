package com.qualiapproche.contexte.enumeration;

import com.qualiapproche.contexte.dto.Libelle;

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
