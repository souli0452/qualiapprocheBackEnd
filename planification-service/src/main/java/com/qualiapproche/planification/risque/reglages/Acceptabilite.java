package com.qualiapproche.planification.risque.reglages;

import com.qualiapproche.planification.risque.Libelle;

/** Ce que la direction pense d'un niveau de criticité (US-06). */
public enum Acceptabilite implements Libelle {
    ACCEPTABLE("Acceptable"),
    TOLERABLE("Tolérable sous surveillance"),
    INACCEPTABLE("Inacceptable");

    private final String libelle;

    Acceptabilite(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }
}
