package com.qualiapproche.evaluation.enumeration;

/** Où en est un programme annuel d'audit. Approuvé, il ne change plus que par une demande de modification. */
public enum StatutProgramme {
    BROUILLON, EN_APPROBATION, A_REPRENDRE, APPROUVE;

    /** Se compose-t-il encore librement ? */
    public boolean estModifiable() {
        return this == BROUILLON || this == A_REPRENDRE;
    }
}
