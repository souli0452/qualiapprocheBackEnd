package com.qualiapproche.contexte.pip.enumeration;

public enum TypeRelance implements Libelle {
    RAPPEL_NORMAL("Rappel normal"),
    ALERTE_DIRECTION("Alerte direction");

    private final String libelle;

    TypeRelance(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }
}
