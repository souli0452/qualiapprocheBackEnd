package com.qualiapproche.contexte.enumeration;

import com.qualiapproche.contexte.dto.Libelle;

/** L'avancement d'une analyse ; finalisée, elle ne se modifie plus (RG-ENJ-033). */
public enum StatutAnalyse implements Libelle {
    BROUILLON("Brouillon"),
    EN_COURS("En cours"),
    FINALISEE("Finalisée");

    private final String libelle;

    StatutAnalyse(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }
}
