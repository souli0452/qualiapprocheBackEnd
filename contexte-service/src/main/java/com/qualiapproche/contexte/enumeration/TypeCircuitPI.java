package com.qualiapproche.contexte.enumeration;

import com.qualiapproche.contexte.dto.Libelle;

public enum TypeCircuitPI implements Libelle {
    CIRCUIT_QUALIFICATION("Circuit qualification"),
    CIRCUIT_REVUE("Circuit révue périodique"),
    CIRCUIT_CONFLIT("Circuit arbitrage/conflit");

    private final String libelle;

    TypeCircuitPI(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }
}
