package com.qualiapproche.planification.surveillance;

import java.util.UUID;

/**
 * La réévaluation d'un risque demandée depuis une alerte. Écoutée de façon synchrone par
 * {@code ReouverturesSurAlerte}, dans la transaction de la demande : un refus de réouverture
 * annule aussi la demande, et l'alerte reste ouverte.
 */
public record ReouvertureRisqueDemandee(
        UUID alerteId,
        UUID risqueId,
        UUID directionId,
        String motif) {
}
