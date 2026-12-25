package com.qualiapproche.contexte.pip.enumeration;

public enum StatutActionPI implements Libelle {
    BROUILLON("Brouillon"),
    EN_COURS("En cours"),
    REALISEE("Réalisée"),
    ABANDONNEE("Abandonnée");

    private final String libelle;

    StatutActionPI(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }

    public boolean estFigee() {
        return this == REALISEE || this == ABANDONNEE;
    }
}
