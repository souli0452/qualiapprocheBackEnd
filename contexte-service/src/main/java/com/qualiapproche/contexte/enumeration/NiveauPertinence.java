package com.qualiapproche.contexte.enumeration;

import com.qualiapproche.contexte.dto.Libelle;

/** La décision de pertinence, toujours humaine (RG-ENJ-020). */
public enum NiveauPertinence implements Libelle {
    PERTINENT("Pertinent"),
    NON_PERTINENT("Non pertinent");

    private final String libelle;

    NiveauPertinence(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }
}
