package com.qualiapproche.contexte.pip.enumeration;

public enum StatutCampagneRevue implements Libelle {
    EN_PREPARATION("En préparation"),
    EN_COURS("En cours"),
    TERMINEE("Terminée"),
    ANNULEE("Annulée");

    private final String libelle;

    StatutCampagneRevue(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }
}
