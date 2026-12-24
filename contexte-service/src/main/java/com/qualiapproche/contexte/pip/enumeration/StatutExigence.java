package com.qualiapproche.contexte.pip.enumeration;

public enum StatutExigence implements Libelle {
    PROPOSEE("Proposée"),
    VALIDEE("Validée"),
    EN_TRAITEMENT("En traitement"),
    TRAITEE("Traitée"),
    OBSOLETE("Obsolète");

    private final String libelle;

    StatutExigence(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }

    /** Une exigence validée n'est jamais supprimée : modifiable avant validation, figée ensuite sauf passage à OBSOLETE. */
    public boolean modifiable() {
        return this == PROPOSEE;
    }
}
