package com.qualiapproche.planification.service;

import com.qualiapproche.planification.entities.Opportunite;
import com.qualiapproche.planification.entities.Risque;
import com.qualiapproche.planification.enumeration.OptionTraitement;
import com.qualiapproche.planification.enumeration.StatutOpportunite;
import com.qualiapproche.planification.enumeration.StatutRisque;
import com.qualiapproche.planification.enumeration.TypeElementRO;

import java.util.Set;
import java.util.UUID;

/**
 * Ce que les actions ont besoin de savoir du risque ou de l'opportunité qui les motive.
 *
 * @param executoire une action ajoutée maintenant est confiée aussitôt à son responsable
 * @param refus      pourquoi le dossier n'admet pas d'action à ce stade, ou {@code null} s'il en admet
 */
record DossierATraiter(TypeElementRO type, UUID id, String reference, String intitule, UUID directionId, UUID processusId,
                       String processusLibelle, String responsableId, boolean executoire, String refus, Journal.Objet objet) {

    /** L'analyse propose le plan, la validation le complète, le traitement et la réévaluation y ajoutent. */
    private static final Set<StatutRisque> RISQUE_OUVERT = Set.of(StatutRisque.EN_ANALYSE, StatutRisque.A_VALIDER,
            StatutRisque.EN_TRAITEMENT, StatutRisque.A_REEVALUER);
    private static final Set<StatutOpportunite> OPPORTUNITE_OUVERTE = Set.of(StatutOpportunite.IDENTIFIEE,
            StatutOpportunite.EVALUEE, StatutOpportunite.EN_CONCRETISATION);

    static DossierATraiter de(Risque r) {
        String refus = null;
        if (r.isArchive() || !RISQUE_OUVERT.contains(r.getStatut())) {
            refus = "Le risque " + r.getReference() + " n'admet pas d'action à ce stade.";
        } else if (r.getOptionTraitement() == OptionTraitement.ACCEPTER) {
            refus = "Ce risque est accepté : il n'appelle pas d'action. Changez d'abord l'option de traitement.";
        }
        return new DossierATraiter(TypeElementRO.RISQUE, r.getId(), r.getReference(), r.getIntitule(), r.getDirectionId(),
                r.getProcessusId(), r.getProcessusLibelle(), r.getResponsableId(), r.getStatut() == StatutRisque.EN_TRAITEMENT,
                refus, RisqueService.objet(r));
    }

    static DossierATraiter de(Opportunite o) {
        String refus = OPPORTUNITE_OUVERTE.contains(o.getStatut()) ? null
                : "L'opportunité " + o.getReference() + " n'admet pas d'action à ce stade.";
        return new DossierATraiter(TypeElementRO.OPPORTUNITE, o.getId(), o.getReference(), o.getIntitule(), o.getDirectionId(),
                o.getProcessusId(), o.getProcessusLibelle(), o.getPorteurId(),
                o.getStatut() == StatutOpportunite.EN_CONCRETISATION, refus, OpportuniteService.objet(o));
    }
}
