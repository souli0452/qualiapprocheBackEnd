package com.qualiapproche.contexte.enumeration;

import com.qualiapproche.contexte.dto.Libelle;

/** L'attention qu'un enjeu pertinent demande (RG-ENJ-025). Ce n'est pas une criticité : aucune échelle commune avec les risques. */
public enum Priorite implements Libelle {
    HAUTE("Haute"),
    MOYENNE("Moyenne"),
    BASSE("Basse");

    private final String libelle;

    Priorite(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }
}
