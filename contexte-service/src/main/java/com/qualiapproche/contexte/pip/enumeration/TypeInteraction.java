package com.qualiapproche.contexte.pip.enumeration;

public enum TypeInteraction implements Libelle {
    REUNION("Réunion"),
    COURRIEL("Courriel"),
    APPEL("Appel"),
    VISITE("Visite"),
    ENQUETE("Enquête"),
    AUTRE("Autre");

    private final String libelle;

    TypeInteraction(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }
}
