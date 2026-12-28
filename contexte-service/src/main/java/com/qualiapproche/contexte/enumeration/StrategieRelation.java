package com.qualiapproche.contexte.enumeration;

import com.qualiapproche.contexte.dto.Libelle;

public enum StrategieRelation implements Libelle {
    PARTENARIAT_APPROFONDI("Partenariat approfondi"),
    COLLABORATION_ACTIVE("Collaboration active"),
    INFORMATION_REGULIERE("Information régulière"),
    SURVEILLANCE_PASSIVE("Surveillance passive"),
    GESTION_CONFLITS("Gestion des conflits"),
    MAINTIEN_MINIMAL("Maintien minimal");

    /** À partir de cette note (sur 4), le pouvoir ou l'intérêt est tenu pour fort. */
    private static final int FORT = 3;

    private final String libelle;

    StrategieRelation(String libelle) {
        this.libelle = libelle;
    }

    /** La stratégie que propose la matrice pouvoir / intérêt ; le responsable peut en retenir une autre. */
    public static StrategieRelation proposee(int pouvoir, int interet) {
        if (pouvoir >= FORT) {
            return interet >= FORT ? PARTENARIAT_APPROFONDI : COLLABORATION_ACTIVE;
        }
        return interet >= FORT ? INFORMATION_REGULIERE : SURVEILLANCE_PASSIVE;
    }

    @Override
    public String libelle() {
        return libelle;
    }
}
