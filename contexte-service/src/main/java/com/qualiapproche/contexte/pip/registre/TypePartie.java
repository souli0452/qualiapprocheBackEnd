package com.qualiapproche.contexte.pip.registre;

public enum TypePartie implements Libelle {
    INTERNE("Interne"),
    EXTERNE("Externe");

    private final String libelle;

    TypePartie(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }
}
