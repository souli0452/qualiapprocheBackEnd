package com.qualiapproche.planification.enumeration;

import com.qualiapproche.planification.dto.Libelle;

/** D'où vient le risque (réponse n° 17). Les codes sont fixes ; la méthode d'identification y est fusionnée. */
public enum SourceIdentification implements Libelle {
    ATELIER("Atelier"),
    AUDIT("Audit"),
    NON_CONFORMITE("Non-conformité"),
    RECLAMATION("Réclamation"),
    REVUE_DIRECTION("Revue de direction"),
    VEILLE("Veille"),
    ENJEU("Enjeu"),
    PARTIE_INTERESSEE("Partie intéressée"),
    CHECK_LIST("Check-list"),
    INCIDENT("Incident"),
    AUTRE("Autre");

    private final String libelle;

    SourceIdentification(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }
}
