package com.qualiapproche.contexte.enumeration;

import com.qualiapproche.contexte.dto.Libelle;

/** La nature d'une action de traitement. */
public enum TypeActionEnjeu implements Libelle {
    ATTENUATION("Atténuation"),
    EXPLOITATION("Exploitation"),
    ADAPTATION("Adaptation"),
    PREVENTION("Prévention"),
    COMMUNICATION("Communication"),
    FORMATION("Formation"),
    ETUDE("Étude"),
    INVESTISSEMENT("Investissement"),
    SURVEILLANCE_RENFORCEE("Surveillance renforcée");

    private final String libelle;

    TypeActionEnjeu(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }
}
