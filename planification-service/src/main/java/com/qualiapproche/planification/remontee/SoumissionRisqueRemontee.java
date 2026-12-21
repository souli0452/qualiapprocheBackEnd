package com.qualiapproche.planification.remontee;

import com.qualiapproche.planification.risque.RisqueDto;

import java.util.UUID;

public interface SoumissionRisqueRemontee {

    /**
     * Valide automatiquement l'Identification et ouvre l'Analyse, sans court-circuiter le moteur.
     * À raccorder à une opération dédiée de RisqueService/CircuitDesRisques.
     */
    RisqueDto soumettreDepuisRemontee(UUID risqueId, UUID propositionId);
}
