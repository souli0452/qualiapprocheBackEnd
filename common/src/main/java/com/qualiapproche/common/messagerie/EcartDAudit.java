package com.qualiapproche.common.messagerie;

import com.qualiapproche.common.dto.NonConformiteDAuditDto;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

/**
 * Un écart d'audit publié, qu'evaluation-service confie au courtier pour qu'amelioration-service
 * en ouvre le dossier de non-conformité et le soumette au pilote.
 *
 * <p>Le message part de la boîte d'envoi, dans la transaction qui publie l'écart : il n'existe que
 * si la publication est validée, et il est retenté jusqu'à être livré. Aucun plafond par passage,
 * aucun jeton qui expire en route : c'est ce qui laissait des écarts sans dossier.</p>
 *
 * <p>Le dossier s'ouvre au nom de l'auditeur qui a publié l'écart ({@link #auteurId}), rangé dans
 * la direction de l'audit ({@link #directionId}). Rejoué, le message rend le dossier déjà ouvert
 * pour la même clé d'origine : la livraison « au moins une fois » ne double rien.</p>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EcartDAudit {
    /** Ce que le dossier reprend de l'écart, clé d'origine comprise. */
    private NonConformiteDAuditDto ecart;
    /** L'auditeur qui a publié l'écart : le dossier est le sien. */
    private String auteurId;
    /** Son nom, pour l'attribution ; facultatif. */
    private String auteurNom;
    /** La direction de l'audit, où le dossier est rangé. */
    private UUID directionId;
    /**
     * Rattrapage d'un écart déjà transmis dont le numéro manque (transmis avant la migration V15
     * d'evaluation-service) : retrouver le dossier par sa clé et renvoyer son numéro, <b>sans
     * jamais en ouvrir un</b>. Introuvable, l'écart est laissé tel quel.
     */
    private boolean rattrapage;
}
