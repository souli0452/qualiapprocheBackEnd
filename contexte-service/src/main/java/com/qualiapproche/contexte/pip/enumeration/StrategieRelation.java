package com.qualiapproche.contexte.pip.enumeration;

public enum StrategieRelation implements Libelle {
    PARTENARIAT_APPROFONDI("Partenariat approfondi"),
    COLLABORATION_ACTIVE("Collaboration active"),
    INFORMATION_REGULIERE("Information régulière"),
    SURVEILLANCE_PASSIVE("Surveillance passive"),
    GESTION_CONFLITS("Gestion des conflits"),
    MAINTIEN_MINIMAL("Maintien minimal");

    private final String libelle;

    StrategieRelation(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }
}
