package com.qualiapproche.planification.enumeration;

import com.qualiapproche.planification.dto.Libelle;

/** Le niveau d'un score de criticité, d'après les seuils des réglages. */
public enum NiveauCriticite implements Libelle {
    FAIBLE("Faible"),
    MODERE("Modéré"),
    ELEVE("Élevé"),
    CRITIQUE("Critique");

    private final String libelle;

    NiveauCriticite(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }
}
