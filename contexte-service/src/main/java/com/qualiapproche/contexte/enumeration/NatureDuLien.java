package com.qualiapproche.contexte.enumeration;

import com.qualiapproche.contexte.dto.Libelle;

import java.util.Arrays;

/** Ce que l'enjeu est au risque ou à l'opportunité, et le nom que le module Risques donne à cette relation. */
public enum NatureDuLien implements Libelle {
    DECOULE_DE("Découle de l'enjeu", "A_L_ORIGINE"),
    AGGRAVE("Aggravé par l'enjeu", "AGGRAVANT"),
    ATTENUE("Atténué par l'enjeu", "ATTENUANT");

    private final String libelle;
    private final String chezLesRisques;

    NatureDuLien(String libelle, String chezLesRisques) {
        this.libelle = libelle;
        this.chezLesRisques = chezLesRisques;
    }

    @Override
    public String libelle() {
        return libelle;
    }

    public String chezLesRisques() {
        return chezLesRisques;
    }

    /** La nature d'un lien relu, ou {@code null} si le module Risques l'a qualifié autrement. */
    public static NatureDuLien lire(String chezLesRisques) {
        return Arrays.stream(values()).filter(n -> n.chezLesRisques.equals(chezLesRisques)).findFirst().orElse(null);
    }
}
