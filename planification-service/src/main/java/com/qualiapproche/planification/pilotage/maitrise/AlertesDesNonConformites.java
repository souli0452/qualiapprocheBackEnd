package com.qualiapproche.planification.pilotage.maitrise;

import com.qualiapproche.common.dto.maitrise.NcDuProcessusDto;
import com.qualiapproche.common.dto.maitrise.PlanActionDuProcessusDto;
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
 * Les alertes que lit le module Non-conformités, au nom du service :
 *
 * <ul>
 *   <li><b>AL-04</b> — NC non close dont le dossier n'a pas évolué depuis {@code seuil} jours.
 *       Faute de date d'étape côté module, c'est la dernière modification du dossier qui compte ;</li>
 *   <li><b>AL-05</b> — action d'un plan d'action non soldée, {@code seuil} jours après son échéance.</li>
 * </ul>
 */
@Component
@RequiredArgsConstructor
public class AlertesDesNonConformites implements SourceDAlertes {

    static final String AL_04 = "AL-04";
    static final String AL_05 = "AL-05";

    private final AmeliorationClient amelioration;

    @Override
    public Set<String> regles() {
        return Set.of(AL_04, AL_05);
    }

    @Override
    public List<Candidat> candidats(Contexte c) {
        List<Candidat> candidats = new ArrayList<>();
        if (c.active(AL_04)) {
            for (NcDuProcessusDto nc : RelaisDeLUtilisateur.auNomDuService(() -> amelioration.nonConformites(c.structureId()))) {
                if (nc.close() || nc.derniereEvolution() == null) {
                    continue;
                }
                long jours = ChronoUnit.DAYS.between(nc.derniereEvolution().toLocalDate(), c.aujourdhui());
                if (jours > c.seuil(AL_04)) {
                    candidats.add(new Candidat(AL_04, ObjetCible.NON_CONFORMITE, nc.id(), "NC " + nc.numeroReference()
                            + (nc.etape() == null ? "" : " à l'étape « " + nc.etape() + " »") + " sans évolution depuis "
                            + jours + " jours."));
                }
            }
        }
        if (c.active(AL_05)) {
            for (PlanActionDuProcessusDto p : RelaisDeLUtilisateur.auNomDuService(() -> amelioration.plans(c.structureId()))) {
                if (p.soldee() || p.dateEcheance() == null) {
                    continue;
                }
                long retard = ChronoUnit.DAYS.between(p.dateEcheance(), c.aujourdhui());
                if (retard > c.seuil(AL_05)) {
                    candidats.add(new Candidat(AL_05, ObjetCible.PLAN_ACTION, p.id(), "Action de la NC " + p.numeroNc()
                            + (p.responsableNom() == null ? "" : " (" + p.responsableNom() + ")") + " échue depuis "
                            + retard + (retard > 1 ? " jours" : " jour") + ", non soldée."));
                }
            }
        }
        return candidats;
    }
}
