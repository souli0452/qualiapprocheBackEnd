package com.qualiapproche.contexte.enumeration;

import com.qualiapproche.contexte.dto.Libelle;

/** Le terme auquel l'enjeu pèse. */
public enum Horizon implements Libelle {
    COURT("Court terme (moins d'un an)"),
    MOYEN("Moyen terme (un à trois ans)"),
    LONG("Long terme (plus de trois ans)");

    private final String libelle;

    Horizon(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }
}
