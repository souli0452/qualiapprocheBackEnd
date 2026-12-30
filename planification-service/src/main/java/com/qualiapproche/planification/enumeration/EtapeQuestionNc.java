package com.qualiapproche.planification.enumeration;

import com.qualiapproche.planification.dto.Libelle;

/** L'étape du circuit NC où la question « des risques ou opportunités découlent-ils de la NC ? » est posée. */
public enum EtapeQuestionNc implements Libelle {
    SUIVI_RQ("Suivi RQ"),
    CLOTURE("Clôture");

    private final String libelle;

    EtapeQuestionNc(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }
}
