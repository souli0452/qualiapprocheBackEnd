package com.qualiapproche.planification.pilotage.journal;

/** La nature d'une ligne de journal. */
public enum ActionJournal {
    CREATION,
    MODIFICATION,
    DESACTIVATION,
    SOUMISSION,
    VALIDATION,
    REJET,
    /** Le pilote valide la valeur qu'il a saisie lui-même. */
    AUTO_VALIDATION,
    /** Une valeur validée remplacée par sa rectification acceptée. */
    RECTIFICATION,
    /** L'autorité de validation confirme la validation du pilote. */
    CONFIRMATION,
    /** L'autorité de validation renvoie le résultat au pilote. */
    RENVOI,
    /** Un risque sous surveillance ou clos est rouvert : une nouvelle revue commence. */
    REOUVERTURE,
    /** Une fiche du registre des risques est archivée, ou en sort. */
    ARCHIVAGE,
    DESARCHIVAGE
}
