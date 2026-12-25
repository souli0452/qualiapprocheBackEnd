package com.qualiapproche.contexte.pip.enumeration;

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
