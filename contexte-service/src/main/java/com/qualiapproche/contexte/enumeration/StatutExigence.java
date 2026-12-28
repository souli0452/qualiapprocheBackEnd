package com.qualiapproche.contexte.enumeration;

import com.qualiapproche.contexte.dto.Libelle;

public enum StatutExigence implements Libelle {
    A_ANALYSER("À analyser"),
    RETENUE("Retenue"),
    NON_TRAITEE("Non traitée"),
    NON_PERTINENTE("Non pertinente"),
    OBSOLETE("Obsolète");

    private final String libelle;

    StatutExigence(String libelle) {
        this.libelle = libelle;
    }

    @Override
    public String libelle() {
        return libelle;
    }

    /**
     * Les suites admises. Une exigence écartée ou retenue peut être rouverte à l'analyse ; une exigence
     * obsolète est close : si elle redevient applicable, elle se déclare à nouveau.
     */
    public boolean peutDevenir(StatutExigence suivant) {
        return switch (this) {
            case A_ANALYSER -> suivant != A_ANALYSER;
            case RETENUE -> suivant == A_ANALYSER || suivant == NON_TRAITEE || suivant == OBSOLETE;
            case NON_TRAITEE -> suivant == A_ANALYSER || suivant == RETENUE || suivant == OBSOLETE;
            case NON_PERTINENTE -> suivant == A_ANALYSER || suivant == OBSOLETE;
            case OBSOLETE -> false;
        };
    }

    /** L'organisme renonce à satisfaire l'exigence, ou la dit sans objet. */
    public boolean ecartee() {
        return this == NON_TRAITEE || this == NON_PERTINENTE;
    }

    public boolean modifiable() {
        return this == A_ANALYSER;
    }
}
