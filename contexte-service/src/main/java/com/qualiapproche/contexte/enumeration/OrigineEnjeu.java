package com.qualiapproche.contexte.enumeration;

import com.qualiapproche.contexte.dto.Libelle;

/** D'où vient l'information. */
public enum OrigineEnjeu implements Libelle {
    VEILLE_REGLEMENTAIRE("Veille réglementaire"),
    ETUDE_MARCHE("Étude de marché"),
    RECLAMATION("Réclamation"),
    AUDIT("Audit"),
    REVUE_DIRECTION("Revue de direction"),
    ATELIER("Atelier"),
    RETOUR_PI("Retour d'une partie intéressée"),
    INDICATEUR("Indicateur"),
    INCIDENT("Incident"),
    AUTRE("Autre");

    private final String libelle;

    OrigineEnjeu(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }
}
