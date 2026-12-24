package com.qualiapproche.contexte.enumeration;

import com.qualiapproche.contexte.dto.Libelle;

public enum ConclusionAxe implements Libelle {
    PERTINENT("Pertinent"),
    NON_PERTINENT("Non pertinent"),
    SANS_OBJET("Sans objet");

    private final String libelle;

    ConclusionAxe(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }
}
