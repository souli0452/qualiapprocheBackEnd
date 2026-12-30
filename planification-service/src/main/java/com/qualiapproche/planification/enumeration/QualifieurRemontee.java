package com.qualiapproche.planification.enumeration;

import com.qualiapproche.planification.dto.Libelle;

/** Qui qualifie les remontées déclarées depuis une non-conformité. */
public enum QualifieurRemontee implements Libelle {
    RESPONSABLE_RISQUES("Responsable management des risques"),
    PILOTE_PROCESSUS("Pilote du processus de la NC"),
    RESPONSABLE_QUALITE("Responsable qualité");

    private final String libelle;

    QualifieurRemontee(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }
}
