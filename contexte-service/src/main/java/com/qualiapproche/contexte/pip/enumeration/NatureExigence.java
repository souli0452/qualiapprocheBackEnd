package com.qualiapproche.contexte.pip.enumeration;

public enum NatureExigence implements Libelle {
    LEGALE("Légale"),
    REGLEMENTAIRE("Réglementaire"),
    CONTRACTUELLE("Contractuelle"),
    NORMATIVE("Normative"),
    VOLONTAIRE("Volontaire");

    private final String libelle;

    NatureExigence(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }

    /** Exigence impérative dont le non-traitement déclenche un arbitrage direction. */
    public boolean imperativeArbitrage() {
        return this == LEGALE || this == CONTRACTUELLE;
    }
}
