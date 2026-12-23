package com.qualiapproche.contexte.enumeration;

import com.qualiapproche.contexte.dto.Libelle;

/** Un enjeu naît dans l'organisme ou hors de lui. */
public enum TypeEnjeu implements Libelle {
    INTERNE("Interne"),
    EXTERNE("Externe");

    private final String libelle;

    TypeEnjeu(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }
}
