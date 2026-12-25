package com.qualiapproche.contexte.pip.enumeration;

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
