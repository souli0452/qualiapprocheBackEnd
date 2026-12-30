package com.qualiapproche.planification.enumeration;

import com.qualiapproche.planification.dto.Libelle;

/** Le cycle de vie d'un périmètre d'analyse (complément au diagramme de classes, règle PA-04). */
public enum StatutPerimetre implements Libelle {
    EN_PREPARATION("En préparation"),
    ACTIF("Actif"),
    CLOS("Clos");

    private final String libelle;

    StatutPerimetre(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }
}
