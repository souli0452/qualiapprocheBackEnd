package com.qualiapproche.contexte.enumeration;

import com.qualiapproche.contexte.dto.Libelle;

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
