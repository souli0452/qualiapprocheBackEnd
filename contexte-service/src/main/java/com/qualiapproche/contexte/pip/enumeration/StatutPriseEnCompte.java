package com.qualiapproche.contexte.pip.enumeration;

public enum StatutPriseEnCompte implements Libelle {
    EN_ATTENTE("En attente"),
    EN_COURS("En cours"),
    REALISEE("Réalisée"),
    REPORTEE("Reportée"),
    ANNULEE("Annulée");

    private final String libelle;

    StatutPriseEnCompte(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }
}
