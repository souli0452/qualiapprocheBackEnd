package com.qualiapproche.contexte.pip.enumeration;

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
