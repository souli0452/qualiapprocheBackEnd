package com.qualiapproche.common.messagerie;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

/**
 * La réponse d'amelioration-service à un {@link EcartDAudit} : le dossier ouvert pour cet écart,
 * qu'evaluation-service inscrit sur le constat ou le critère d'origine. Tant qu'elle n'est pas
 * reçue, l'écart compte parmi ceux qui attendent leur transmission, et l'audit ne se clôture pas.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EcartDAuditTransmis {
    /** La clé d'origine de l'écart : « AUDIT-CONSTAT:&lt;uuid&gt; » ou « AUDIT-RQAPBF:&lt;uuid&gt; ». */
    private String cleOrigine;
    private UUID nonConformiteId;
    private String numeroReference;
}
