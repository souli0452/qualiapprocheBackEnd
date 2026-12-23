package com.qualiapproche.contexte.enumeration;

import com.qualiapproche.contexte.dto.Libelle;

/** L'influence de l'enjeu sur l'organisme (§4.1, note 1 : facteurs positifs ou négatifs). */
public enum SensInfluence implements Libelle {
    FAVORABLE("Favorable"),
    DEFAVORABLE("Défavorable"),
    MIXTE("Mixte");

    private final String libelle;

    SensInfluence(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }
}
