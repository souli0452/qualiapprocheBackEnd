package com.qualiapproche.contexte.enumeration;

import com.qualiapproche.contexte.dto.Libelle;

public enum StatutClimat implements Libelle {
    BROUILLON("Brouillon"),
    SOUMISE("Soumise à la direction"),
    ACTIVE("En vigueur"),
    ARCHIVEE("Archivée");

    private final String libelle;

    StatutClimat(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }
}
