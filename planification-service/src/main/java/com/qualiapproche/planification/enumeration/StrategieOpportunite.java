package com.qualiapproche.planification.enumeration;

import com.qualiapproche.planification.dto.Libelle;

/** Stratégie choisie par la direction lorsqu'elle retient l'opportunité. */
public enum StrategieOpportunite implements Libelle {
    EXPLOITER("Exploiter"),
    PARTAGER("Partager"),
    AMELIORER("Améliorer"),
    IGNORER("Ignorer");

    private final String libelle;

    StrategieOpportunite(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }
}
