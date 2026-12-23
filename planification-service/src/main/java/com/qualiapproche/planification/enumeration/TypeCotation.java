package com.qualiapproche.planification.enumeration;

import com.qualiapproche.planification.dto.Libelle;

/**
 * Les trois cotations d'un risque (réponse n° 14). « Inhérent » se dit brute ; le « résiduel » est
 * la cotation actuelle enregistrée à la réévaluation, comparée à la cible.
 */
public enum TypeCotation implements Libelle {
    BRUTE("Brute"),
    ACTUELLE("Actuelle"),
    CIBLE("Cible");

    private final String libelle;

    TypeCotation(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }
}
