package com.qualiapproche.evaluation.enumeration;

/** Où en est un rapport global : l'équipe l'élabore, le circuit le vérifie et l'approuve, il est alors diffusé. */
public enum StatutRapportGlobal {
    ELABORATION, EN_VALIDATION, A_REPRENDRE, DIFFUSE;

    /** L'équipe peut-elle encore le corriger ? */
    public boolean estModifiable() {
        return this == ELABORATION || this == A_REPRENDRE;
    }
}
