package com.qualiapproche.planification.pilotage.processus;

/**
 * Ce que l'utilisateur est pour un processus. Pilote et copilote le sont de la structure à
 * laquelle ils appartiennent ; la consultation vient de la portée « toutes structures ».
 */
public enum RoleSurLeProcessus {
    PILOTE,
    COPILOTE,
    CONSULTATION
}
