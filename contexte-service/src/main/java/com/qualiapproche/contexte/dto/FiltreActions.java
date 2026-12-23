package com.qualiapproche.contexte.dto;

import com.qualiapproche.common.plan.StatutAction;

import java.util.List;
import java.util.UUID;

/** Les filtres de la liste transversale des actions. */
public record FiltreActions(String texte, List<StatutAction> statuts, UUID enjeuId, UUID processusId, UUID responsableId,
                            Boolean enRetard) {
}
