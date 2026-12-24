package com.qualiapproche.contexte.enumeration;

import com.qualiapproche.contexte.dto.Libelle;

/** Ce qu'un enjeu peut faire naître dans le module Risques. */
public enum TypeElementLie implements Libelle {
    RISQUE("Risque"),
    OPPORTUNITE("Opportunité");

    private final String libelle;

    TypeElementLie(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }
}
