package com.qualiapproche.contexte.pip.enumeration;

public enum Priorite implements Libelle {
    CRITIQUE("Critique"),
    HAUTE("Haute"),
    NORMALE("Normale"),
    BASSE("Basse");

    private final String libelle;

    Priorite(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }
}
