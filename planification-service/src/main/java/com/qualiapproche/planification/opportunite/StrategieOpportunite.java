package com.qualiapproche.planification.opportunite;

import com.qualiapproche.planification.risque.Libelle;

/** Stratégie choisie par la direction lorsqu'elle retient l'opportunité. */
public enum StrategieOpportunite implements Libelle {
    EXPLOITER("Exploiter"),
    PARTAGER("Partager"),
    AMELIORER("Améliorer");

    private final String libelle;

    StrategieOpportunite(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }
}
