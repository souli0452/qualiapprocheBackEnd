package com.qualiapproche.planification.pilotage.maitrise;

import java.time.LocalDateTime;
import java.util.UUID;

/** La NC déclarée depuis un écart : de quoi l'ouvrir dans son module (« Voir la NC »). */
public record DeclarationNcDto(UUID nonConformiteId, String numeroNc, String periodeLibelle, String declareePar,
                               LocalDateTime dateDeclaration) {
}
