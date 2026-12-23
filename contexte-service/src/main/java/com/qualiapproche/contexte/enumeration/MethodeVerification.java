package com.qualiapproche.contexte.enumeration;

import com.qualiapproche.contexte.dto.Libelle;

/** Comment on saura que l'action a porté. */
public enum MethodeVerification implements Libelle {
    INDICATEUR("Indicateur"),
    AUDIT("Audit"),
    INSPECTION("Inspection"),
    REVUE_DOCUMENTAIRE("Revue documentaire"),
    ENQUETE("Enquête"),
    TEST("Test");

    private final String libelle;

    MethodeVerification(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }
}
