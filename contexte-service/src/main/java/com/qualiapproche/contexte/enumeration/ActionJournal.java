package com.qualiapproche.contexte.enumeration;

/** La nature d'une ligne de journal. */
public enum ActionJournal {
    CREATION,
    MODIFICATION,
    SUPPRESSION,
    EVALUATION,
    /** Un franchissement d'étape du circuit. */
    DECISION,
    ARCHIVAGE,
    FINALISATION
}
