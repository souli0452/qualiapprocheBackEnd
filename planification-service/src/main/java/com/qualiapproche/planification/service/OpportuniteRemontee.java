package com.qualiapproche.planification.service;

import com.qualiapproche.planification.dto.ElementRemontee;
import com.qualiapproche.planification.dto.OpportuniteRemonteeSaisie;
import com.qualiapproche.planification.entities.PropositionRemontee;

import java.util.UUID;

public interface OpportuniteRemontee {

    /**
     * Crée ou complète l'opportunité préremplie. Avec soumettre=true, la soumission effective doit
     * être réalisée par OpportuniteService avant de renvoyer l'élément.
     */
    ElementRemontee integrer(PropositionRemontee proposition, OpportuniteRemonteeSaisie saisie,
                             UUID opportuniteId, boolean soumettre);
}
