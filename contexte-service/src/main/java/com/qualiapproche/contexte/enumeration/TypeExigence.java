package com.qualiapproche.contexte.enumeration;

import com.qualiapproche.contexte.dto.Libelle;

public enum TypeExigence implements Libelle {
    LEGALE("Légale"),
    REGLEMENTAIRE("Réglementaire"),
    CONTRACTUELLE("Contractuelle"),
    NORMATIVE("Normative"),
    STRATEGIQUE("Stratégique"),
    OPERATIONNELLE("Opérationnelle"),
    VOLONTAIRE("Volontaire");

    private final String libelle;

    TypeExigence(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }

    public boolean imperativeArbitrage() {
        return this == LEGALE || this == REGLEMENTAIRE || this == CONTRACTUELLE;
    }
}
