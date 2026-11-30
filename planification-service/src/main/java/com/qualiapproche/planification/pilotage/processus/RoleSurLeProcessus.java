package com.qualiapproche.planification.pilotage.processus;

/**
 * Ce que l'utilisateur est pour un processus. Pilote et copilote le sont par leur nomination
 * (habilitation, UC-20) ; la consultation vient de la portée « toutes structures ».
 */
public enum RoleSurLeProcessus {
    PILOTE,
    COPILOTE,
    CONSULTATION
}
