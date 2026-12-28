package com.qualiapproche.contexte.enumeration;

import com.qualiapproche.contexte.dto.Libelle;

public enum NiveauPriorite implements Libelle {
    CRITIQUE("Critique"),
    HAUTE("Haute"),
    NORMALE("Normale"),
    BASSE("Basse");

    private static final int NOTE_MAX = 4;
    private static final int FORT = 3;

    private final String libelle;

    NiveauPriorite(String libelle) {
        this.libelle = libelle;
    }

    /** La priorité que proposent le pouvoir et l'intérêt, notés de 1 à 4 ; le responsable peut en retenir une autre. */
    public static NiveauPriorite proposee(int pouvoir, int interet) {
        if (pouvoir == NOTE_MAX && interet == NOTE_MAX) {
            return CRITIQUE;
        }
        if (pouvoir >= FORT && interet >= FORT) {
            return HAUTE;
        }
        return pouvoir >= FORT || interet >= FORT ? NORMALE : BASSE;
    }

    @Override
    public String libelle() {
        return libelle;
    }
}
