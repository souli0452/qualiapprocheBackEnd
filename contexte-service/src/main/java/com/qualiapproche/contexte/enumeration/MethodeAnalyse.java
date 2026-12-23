package com.qualiapproche.contexte.enumeration;

import com.qualiapproche.contexte.dto.Libelle;

/** Les deux grilles livrées. */
public enum MethodeAnalyse implements Libelle {
    SWOT("SWOT"),
    PESTEL("PESTEL");

    private final String libelle;

    MethodeAnalyse(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }
}
