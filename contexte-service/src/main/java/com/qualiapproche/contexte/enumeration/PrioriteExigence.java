package com.qualiapproche.contexte.enumeration;

import com.qualiapproche.contexte.dto.Libelle;

public enum PrioriteExigence implements Libelle {
    CRITIQUE("Critique"),
    HAUTE("Haute"),
    NORMALE("Normale"),
    BASSE("Basse");

    private final String libelle;

    PrioriteExigence(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }
}
