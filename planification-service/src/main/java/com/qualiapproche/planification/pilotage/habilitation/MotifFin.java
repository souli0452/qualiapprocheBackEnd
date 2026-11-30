package com.qualiapproche.planification.pilotage.habilitation;

/** Pourquoi une habilitation a pris fin. */
public enum MotifFin {
    /** Un autre pilote a été nommé à sa place. */
    REMPLACEMENT,
    /** La personne quitte la fonction ou l'organisme. */
    DEPART,
    /** Nomination saisie par erreur. */
    ERREUR,
    AUTRE
}
