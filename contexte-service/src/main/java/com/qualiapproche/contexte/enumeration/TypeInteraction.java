package com.qualiapproche.contexte.enumeration;

import com.qualiapproche.contexte.dto.Libelle;

public enum TypeInteraction implements Libelle {
    REUNION("Réunion"),
    COURRIEL("Courriel"),
    APPEL("Appel"),
    VISITE("Visite"),
    ENQUETE("Enquête"),
    COURRIER("Courrier"),
    COMMUNICATION_POLITIQUE("Communication politique"),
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
