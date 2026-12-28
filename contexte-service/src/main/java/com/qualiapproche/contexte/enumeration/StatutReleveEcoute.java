package com.qualiapproche.contexte.enumeration;

import com.qualiapproche.contexte.dto.Libelle;

public enum StatutReleveEcoute implements Libelle {
    BROUILLON("Brouillon"),
    VALIDE("Validé"),
    ARCHIVE("Archivé");

    private final String libelle;

    StatutReleveEcoute(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }
}
