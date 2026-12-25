package com.qualiapproche.contexte.pip.enumeration;

public enum TypeActionPI implements Libelle {
    AMELIORATION("Amélioration"),
    PREVENTION("Prévention"),
    CORRECTION("Correction"),
    COMMUNICATION("Communication"),
    FORMATION("Formation"),
    PROCEDURE("Mise à jour procédure"),
    AUTRE("Autre");

    private final String libelle;

    TypeActionPI(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }
}
