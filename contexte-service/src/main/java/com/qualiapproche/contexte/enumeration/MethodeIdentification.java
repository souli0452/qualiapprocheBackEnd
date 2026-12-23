package com.qualiapproche.contexte.enumeration;

import com.qualiapproche.contexte.dto.Libelle;

/** Par où l'enjeu est entré au registre ; posée par le système, jamais saisie. */
public enum MethodeIdentification implements Libelle {
    DIRECTE("Saisie directe"),
    SWOT("Analyse SWOT"),
    PESTEL("Analyse PESTEL");

    private final String libelle;

    MethodeIdentification(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }
}
