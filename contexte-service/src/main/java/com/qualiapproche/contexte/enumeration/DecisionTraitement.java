package com.qualiapproche.contexte.enumeration;

import com.qualiapproche.contexte.dto.Libelle;

public enum DecisionTraitement implements Libelle {
    RETENUE("Retenue"),
    NON_RETENUE("Non retenue");

    private final String libelle;

    DecisionTraitement(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }
}
