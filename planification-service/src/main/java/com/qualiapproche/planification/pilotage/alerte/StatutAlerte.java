package com.qualiapproche.planification.pilotage.alerte;

/** Le cycle de vie d'une alerte : active, traitée par l'utilisateur, ou levée d'elle-même. */
public enum StatutAlerte {
    ACTIVE,
    /** Vue et prise en charge ; reste en vie tant que sa condition demeure, sans être notifiée de nouveau. */
    TRAITEE,
    /** Sa condition a disparu. */
    LEVEE_AUTO
}
