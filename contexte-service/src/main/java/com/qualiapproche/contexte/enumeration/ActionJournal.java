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
    REACTIVATION,
    FUSION,
    /** Une revue ouverte, instruite ou reportée. */
    REVUE,
    /** Un relevé de surveillance. */
    RELEVE,
    FINALISATION,
    EXPORT,
    /** Une synthèse figée pour la revue de direction. */
    SYNTHESE
}
