package com.qualiapproche.contexte.enumeration;

import com.qualiapproche.contexte.dto.Libelle;

/** La suite qu'une revue propose de donner à l'enjeu. */
public enum DecisionDeRevue implements Libelle {
    MAINTENIR("Maintenir"),
    MODIFIER("Modifier"),
    NON_PERTINENT("Déclarer non pertinent"),
    ARCHIVER("Archiver"),
    /** Un nouveau traitement, avec de nouvelles actions. */
    RELANCER("Relancer un traitement");

    private final String libelle;

    DecisionDeRevue(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }
}
