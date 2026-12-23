package com.qualiapproche.contexte.enumeration;

import com.qualiapproche.contexte.dto.Libelle;

/** Comment la pertinence se détermine. Les autres méthodes du dossier relèvent d'un lot ultérieur. */
public enum TypeMethode implements Libelle {
    QUALITATIVE("Évaluation qualitative simple"),
    PONDEREE("Cotation pondérée");

    private final String libelle;

    TypeMethode(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }
}
