package com.qualiapproche.contexte.enumeration;

import com.qualiapproche.contexte.dto.Libelle;

public enum MethodePertinence implements Libelle {
    GRILLE_MULTICRITERE("Grille multi-critère"),
    MATRICE_POUVOIR_INTERET("Matrice pouvoir/intérêt"),
    ANALYSE_STAKEHOLDERS("Analyse stakeholders"),
    AUTRE("Autre");

    private final String libelle;

    MethodePertinence(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }
}
