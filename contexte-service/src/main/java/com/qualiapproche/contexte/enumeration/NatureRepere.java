package com.qualiapproche.contexte.enumeration;

import com.qualiapproche.contexte.dto.Libelle;

/** À quoi un enjeu pertinent se rattache : la stratégie, ou ce que le système de management doit produire. */
public enum NatureRepere implements Libelle {
    ORIENTATION("Orientation stratégique"),
    RESULTAT_ATTENDU("Résultat attendu du SMQ");

    private final String libelle;

    NatureRepere(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }
}
