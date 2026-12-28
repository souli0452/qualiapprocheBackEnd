package com.qualiapproche.contexte.enumeration;

import com.qualiapproche.contexte.dto.Libelle;

public enum ModePriseEnCompte implements Libelle {
    PROCESSUS("Processus"),
    PROCEDURE("Procédure"),
    OBJECTIF("Objectif qualité"),
    INDICATEUR("Indicateur"),
    FORMATION("Formation"),
    COMMUNICATION("Communication"),
    DOCUMENT("Document"),
    AUTRE("Autre");

    private final String libelle;

    ModePriseEnCompte(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }
}
