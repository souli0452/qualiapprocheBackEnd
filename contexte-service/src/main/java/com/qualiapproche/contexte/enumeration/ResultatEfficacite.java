package com.qualiapproche.contexte.enumeration;

import com.qualiapproche.contexte.dto.Libelle;

/** Ce que le plan a produit, mesuré à son critère. */
public enum ResultatEfficacite implements Libelle {
    EFFICACE("Efficace"),
    PARTIELLEMENT_EFFICACE("Partiellement efficace"),
    NON_EFFICACE("Non efficace");

    private final String libelle;

    ResultatEfficacite(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }
}
