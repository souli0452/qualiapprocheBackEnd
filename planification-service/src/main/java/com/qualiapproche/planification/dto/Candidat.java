package com.qualiapproche.planification.dto;

import com.qualiapproche.planification.enumeration.ObjetCible;

import java.util.UUID;

/**
 * Une condition d'alerte relevée par une source : la règle, l'objet, le message.
 *
 * @param niveauCode un niveau qui remplace celui de la règle (AL-03 au-delà de 15 jours) ; vide sinon
 */
public record Candidat(String typeCode, ObjetCible objetType, UUID objetId, String message, String niveauCode) {

    public Candidat(String typeCode, ObjetCible objetType, UUID objetId, String message) {
        this(typeCode, objetType, objetId, message, null);
    }
}
