package com.qualiapproche.contexte.enumeration;

import com.qualiapproche.contexte.dto.Libelle;

public enum ResultatProposePI implements Libelle {
    PERTINENTE("Pertinente"),
    A_REEXAMINER("À réexaminer"),
    NON_PERTINENTE("Non pertinente"),
    EN_ATTENTE("En attente");

    private final String libelle;

    ResultatProposePI(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }
}
