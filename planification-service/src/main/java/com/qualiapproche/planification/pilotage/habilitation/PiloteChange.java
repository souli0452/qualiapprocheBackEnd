package com.qualiapproche.planification.pilotage.habilitation;

import java.util.UUID;

/**
 * Le pilote d'un processus a changé : nommé, remplacé, ou parti sans successeur ({@code piloteId}
 * vide). Publié dans la transaction de l'habilitation, écouté après sa validation : les résultats
 * en attente de décision passent au nouveau pilote dans le circuit.
 */
public record PiloteChange(UUID directionId, UUID processusId, String piloteId) {
}
