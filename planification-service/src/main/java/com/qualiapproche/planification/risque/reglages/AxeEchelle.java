package com.qualiapproche.planification.risque.reglages;

import com.qualiapproche.planification.risque.Libelle;

/** Les deux axes de la cotation d'un risque. */
public enum AxeEchelle implements Libelle {
    PROBABILITE("Probabilité"),
    GRAVITE("Gravité");

    private final String libelle;

    AxeEchelle(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }
}
