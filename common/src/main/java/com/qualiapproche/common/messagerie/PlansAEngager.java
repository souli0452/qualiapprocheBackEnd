package com.qualiapproche.common.messagerie;

import com.qualiapproche.common.utils.OrigineDuPlan;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

/**
 * Demande à amelioration-service d'engager les plans proposés pour une source : la décision qui
 * les rendait exécutoires vient d'être prise (le traitement d'un risque est validé).
 *
 * <p>Les plans sont confiés à leurs responsables et entrent dans leur circuit au nom de
 * {@link #auteurId}, qui a pris la décision. Rejouée, la demande est sans effet : un plan déjà
 * engagé n'est pas repris.</p>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PlansAEngager {
    private OrigineDuPlan origine;
    private UUID sourceId;
    private String auteurId;
    private String auteurNom;
    private UUID directionId;
}
