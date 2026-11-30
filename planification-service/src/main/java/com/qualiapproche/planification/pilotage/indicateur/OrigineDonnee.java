package com.qualiapproche.planification.pilotage.indicateur;

/** D'où vient la valeur d'un indicateur : une saisie, ou une interface qui l'alimente. */
public enum OrigineDonnee {

    MANUELLE("Saisie manuelle"),
    AUTOMATIQUE("Alimentation automatique");

    private final String libelle;

    OrigineDonnee(String libelle) {
        this.libelle = libelle;
    }

    public String libelle() {
        return libelle;
    }
}
