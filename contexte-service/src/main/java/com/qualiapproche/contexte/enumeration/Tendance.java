package com.qualiapproche.contexte.enumeration;

import com.qualiapproche.contexte.dto.Libelle;

/** L'évolution observée de l'enjeu ; à la hausse, elle élève la priorité. */
public enum Tendance implements Libelle {
    EN_HAUSSE("En hausse"),
    STABLE("Stable"),
    EN_BAISSE("En baisse"),
    INCONNUE("Inconnue");

    private final String libelle;

    Tendance(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }
}
