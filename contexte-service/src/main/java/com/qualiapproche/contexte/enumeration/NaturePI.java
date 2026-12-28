package com.qualiapproche.contexte.enumeration;

import com.qualiapproche.contexte.dto.Libelle;

public enum NaturePI implements Libelle {
    CLIENT("Client"),
    FOURNISSEUR("Fournisseur"),
    PARTENAIRE("Partenaire"),
    PERSONNEL("Personnel"),
    ACTIONNAIRE("Actionnaire"),
    AUTORITE_REGLEMENTAIRE("Autorité réglementaire"),
    ORGANISME_CERTIFICATION("Organisme de certification"),
    COMMUNAUTE("Communauté"),
    MEDIA("Médias"),
    CONCURRENT("Concurrent"),
    PRESCRIPTEUR("Prescripteur"),
    AUTRE("Autre");

    private final String libelle;

    NaturePI(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }
}
