package com.qualiapproche.common.messagerie;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.UUID;

/**
 * Un risque ou une opportunité lié à des enjeux vient de changer. Le module des enjeux en prévient
 * leurs responsables, et n'en tire aucune décision.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RisqueLieModifie {

    /** Ce qui s'est produit. */
    public enum Evenement {
        /** Il vient d'être lié à l'enjeu. */
        LIE,
        CLOS,
        ROUVERT,
        /** Sa criticité vient d'atteindre le niveau le plus haut. */
        CRITIQUE
    }

    private UUID directionId;
    private List<UUID> enjeuIds;
    private String reference;
    private String intitule;
    private Evenement evenement;
}
