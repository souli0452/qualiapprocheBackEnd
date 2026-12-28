package com.qualiapproche.contexte.enumeration;

import com.qualiapproche.contexte.dto.Libelle;

public enum DomaineExigence implements Libelle {
    QUALITE("Qualité"),
    SECURITE("Sécurité"),
    ENVIRONNEMENT("Environnement"),
    SOCIAL("Social"),
    JURIDIQUE("Juridique"),
    TECHNIQUE("Technique"),
    FINANCIER("Financier"),
    RESSOURCES_HUMAINES("Ressources humaines"),
    COMMUNICATION("Communication"),
    AUTRE("Autre");

    private final String libelle;

    DomaineExigence(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }
}
