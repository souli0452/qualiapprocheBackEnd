package com.qualiapproche.contexte.pip.enumeration;

public enum DeclencheurRevue implements Libelle {
    PERIODIQUE("Périodique"),
    INCIDENT("Incident"),
    PLAINTE("Plainte"),
    CHANGEMENT_REGLEMENTAIRE("Changement réglementaire"),
    CHANGEMENT_CONTEXTE("Changement de contexte"),
    NOUVELLE_PI("Nouvelle partie intéressée"),
    A_LA_DEMANDE("À la demande");

    private final String libelle;

    DeclencheurRevue(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }
}
