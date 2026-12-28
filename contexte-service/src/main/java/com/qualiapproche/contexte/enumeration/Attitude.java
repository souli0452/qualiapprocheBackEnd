package com.qualiapproche.contexte.enumeration;

import com.qualiapproche.contexte.dto.Libelle;

public enum Attitude implements Libelle {
    FAVORABLE("Favorable"),
    NEUTRE("Neutre"),
    DEFAVORABLE("Défavorable"),
    HOSTILE("Hostile"),
    INCERTAIN("Incertain");

    private final String libelle;

    Attitude(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }
}
