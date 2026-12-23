package com.qualiapproche.planification.enumeration;

import com.qualiapproche.planification.dto.Libelle;

/** La place d'un moyen de maîtrise dans le nœud papillon : avant l'événement, ou après. */
public enum TypeMoyenMaitrise implements Libelle {
    PREVENTION("Prévention : réduit la probabilité"),
    PROTECTION("Protection : réduit la gravité"),
    DETECTION("Détection : signale l'événement");

    private final String libelle;

    TypeMoyenMaitrise(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }
}
