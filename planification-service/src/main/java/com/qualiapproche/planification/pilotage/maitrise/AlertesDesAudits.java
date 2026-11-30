package com.qualiapproche.planification.pilotage.maitrise;

import com.qualiapproche.common.dto.maitrise.AuditDuProcessusDto;
import com.qualiapproche.common.feign.RelaisDeLUtilisateur;
import com.qualiapproche.planification.pilotage.alerte.Candidat;
import com.qualiapproche.planification.pilotage.alerte.ObjetCible;
import com.qualiapproche.planification.pilotage.alerte.SourceDAlertes;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Les alertes que lit le module Audits, au nom du service :
 *
 * <ul>
 *   <li><b>AL-06</b> — audit du processus en retard de plus de {@code seuil} jours (non démarré
 *       après sa date de début, ou non terminé après sa date de fin) ;</li>
 *   <li><b>AL-07</b> — audit planifié qui commence dans {@code seuil} jours ou moins.</li>
 * </ul>
 */
@Component
@RequiredArgsConstructor
public class AlertesDesAudits implements SourceDAlertes {

    static final String AL_06 = "AL-06";
    static final String AL_07 = "AL-07";
    private static final Set<String> A_VENIR = Set.of("PLANIFIE", "EN_PREPARATION");

    private final EvaluationClient evaluation;

    @Override
    public Set<String> regles() {
        return Set.of(AL_06, AL_07);
    }

    @Override
    public List<Candidat> candidats(Contexte c) {
        if (!c.active(AL_06) && !c.active(AL_07)) {
            return List.of();
        }
        List<Candidat> candidats = new ArrayList<>();
        for (AuditDuProcessusDto a : RelaisDeLUtilisateur.auNomDuService(() -> evaluation.audits(c.structureId()))) {
            if (c.active(AL_06) && a.enRetard() && a.joursDeRetard() != null && a.joursDeRetard() > c.seuil(AL_06)) {
                candidats.add(new Candidat(AL_06, ObjetCible.AUDIT, a.id(), "Audit " + a.reference() + " en retard de "
                        + a.joursDeRetard() + (a.joursDeRetard() > 1 ? " jours." : " jour.")));
            } else if (c.active(AL_07) && A_VENIR.contains(a.statut()) && a.dateDebutPrevue() != null) {
                long dans = ChronoUnit.DAYS.between(c.aujourdhui(), a.dateDebutPrevue());
                if (dans >= 0 && dans <= c.seuil(AL_07)) {
                    candidats.add(new Candidat(AL_07, ObjetCible.AUDIT, a.id(), "Audit " + a.reference()
                            + (dans == 0 ? " prévu aujourd'hui." : " prévu dans " + dans + (dans > 1 ? " jours." : " jour."))));
                }
            }
        }
        return candidats;
    }
}
