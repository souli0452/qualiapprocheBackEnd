package com.qualiapproche.contexte.pip.enumeration;

public enum StatutPI implements Libelle {
    BROUILLON("Brouillon"),
    EN_ANALYSE("En analyse"),
    A_QUALIFIER("À qualifier"),
    QUALIFIEE("Qualifiée"),
    ACTIVE("Active"),
    EN_REVUE("En revue"),
    SUSPENDUE("Suspendue"),
    ARCHIVEE("Archivée"),
    REJETEE("Rejetée");

    private final String libelle;

    StatutPI(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }

    /** Archivée ou rejetée : la fiche ne se modifie plus. */
    public boolean modifiable() {
        return this != ARCHIVEE && this != REJETEE;
    }
}
