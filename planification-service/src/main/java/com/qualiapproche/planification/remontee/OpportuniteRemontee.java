package com.qualiapproche.planification.remontee;

import java.util.UUID;

public interface OpportuniteRemontee {

    /**
     * Crée ou complète l'opportunité préremplie. Avec soumettre=true, la soumission effective doit
     * être réalisée par OpportuniteService avant de renvoyer l'élément.
     */
    ElementRemontee integrer(PropositionRemontee proposition, OpportuniteRemonteeSaisie saisie,
                             UUID opportuniteId, boolean soumettre);
}
