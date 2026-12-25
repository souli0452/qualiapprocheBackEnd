package com.qualiapproche.contexte.pip.enumeration;

public enum FrequenceEchange implements Libelle {
    MENSUELLE("Mensuelle"),
    BIMESTRIELLE("Bimestrielle"),
    TRIMESTRIELLE("Trimestrielle"),
    SEMESTRIELLE("Semestrielle"),
    ANNUELLE("Annuelle"),
    A_LA_DEMANDE("À la demande");

    private final String libelle;

    FrequenceEchange(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }
}
