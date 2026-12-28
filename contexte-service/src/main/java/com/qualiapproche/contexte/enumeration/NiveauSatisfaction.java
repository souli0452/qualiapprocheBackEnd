package com.qualiapproche.contexte.enumeration;

import com.qualiapproche.contexte.dto.Libelle;

public enum NiveauSatisfaction implements Libelle {
    TRES_SATISFAIT("Très satisfait"),
    SATISFAIT("Satisfait"),
    NEUTRE("Neutre"),
    INSATISFAIT("Insatisfait"),
    TRES_INSATISFAIT("Très insatisfait"),
    NON_EVALUE("Non évalué");

    private final String libelle;

    NiveauSatisfaction(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }
}
