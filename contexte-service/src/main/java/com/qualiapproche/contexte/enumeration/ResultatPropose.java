package com.qualiapproche.contexte.enumeration;

import com.qualiapproche.contexte.dto.Libelle;

/** Ce que la cotation propose ; l'évaluateur décide. */
public enum ResultatPropose implements Libelle {
    PERTINENT("Pertinent"),
    A_EXAMINER("À examiner"),
    NON_PERTINENT("Non pertinent");

    private final String libelle;

    ResultatPropose(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }
}
