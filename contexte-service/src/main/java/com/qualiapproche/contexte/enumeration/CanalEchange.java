package com.qualiapproche.contexte.enumeration;

import com.qualiapproche.contexte.dto.Libelle;

public enum CanalEchange implements Libelle {
    REUNION("Réunion"),
    COURRIEL("Courriel"),
    TELEPHONE("Téléphone"),
    VISITE("Visite"),
    SITE_WEB("Site web"),
    RAPPORT("Rapport"),
    RESEAU_SOCIAL("Réseau social"),
    AUTRE("Autre");

    private final String libelle;

    CanalEchange(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }
}
