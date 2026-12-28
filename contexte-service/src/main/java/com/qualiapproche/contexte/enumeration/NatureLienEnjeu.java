package com.qualiapproche.contexte.enumeration;

import com.qualiapproche.contexte.dto.Libelle;

public enum NatureLienEnjeu implements Libelle {
    INTERNE("Enjeu interne"),
    EXTERNE("Enjeu externe"),
    STRATEGIQUE("Enjeu stratégique"),
    REGLEMENTAIRE("Enjeu réglementaire"),
    OPERATIONNEL("Enjeu opérationnel");

    private final String libelle;

    NatureLienEnjeu(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }
}
