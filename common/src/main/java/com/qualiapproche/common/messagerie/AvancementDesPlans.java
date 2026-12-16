package com.qualiapproche.common.messagerie;

import com.qualiapproche.common.utils.OrigineDuPlan;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

/**
 * L'avancement des plans d'action d'une source — un risque, une opportunité —, publié par
 * amelioration-service à chaque changement de l'un d'eux.
 *
 * <p>Un relevé complet plutôt qu'un événement « plan soldé » : il ne se cumule pas, si bien qu'un
 * message relivré ou perdu ne fausse pas le compte — le suivant le rétablit. Le courtier peut
 * livrer dans le désordre : {@link #calculeLe} permet d'écarter un relevé plus ancien que celui
 * déjà appliqué.</p>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AvancementDesPlans {
    private OrigineDuPlan origine;
    private UUID sourceId;
    /** Les plans de la source, propositions comprises. */
    private int total;
    /** Ceux qui sont soldés : réalisés, et leur efficacité reconnue. */
    private int soldes;
    private Instant calculeLe;
}
