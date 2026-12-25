package com.qualiapproche.contexte.pip.enumeration;

public enum ResultatPropose implements Libelle {
    PERTINENTE("Pertinente"),
    A_REEXAMINER("À réexaminer"),
    NON_PERTINENTE("Non pertinente"),
    EN_ATTENTE("En attente");

    private final String libelle;

    ResultatPropose(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }
}
