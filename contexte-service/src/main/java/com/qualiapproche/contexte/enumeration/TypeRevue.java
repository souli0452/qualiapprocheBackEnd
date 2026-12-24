package com.qualiapproche.contexte.enumeration;

import com.qualiapproche.contexte.dto.Libelle;

/** Ce qui a fait ouvrir la revue d'un enjeu. */
public enum TypeRevue implements Libelle {
    PERIODIQUE("Périodique"),
    EVENEMENTIELLE("Événementielle"),
    REVUE_DIRECTION("Demandée par la revue de direction"),
    REACTIVATION("Réactivation d'un enjeu archivé");

    private final String libelle;

    TypeRevue(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }
}
