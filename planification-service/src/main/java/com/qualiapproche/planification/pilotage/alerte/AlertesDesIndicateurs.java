package com.qualiapproche.planification.pilotage.alerte;

import com.qualiapproche.planification.pilotage.calcul.EvaluationIndicateur;
import com.qualiapproche.planification.pilotage.calcul.EvaluationIndicateurRepository;
import com.qualiapproche.planification.pilotage.exercice.Exercice;
import com.qualiapproche.planification.pilotage.exercice.ExerciceRepository;
import com.qualiapproche.planification.pilotage.exercice.StatutExercice;
import com.qualiapproche.planification.pilotage.indicateur.Indicateur;
import com.qualiapproche.planification.pilotage.indicateur.IndicateurRepository;
import com.qualiapproche.planification.pilotage.indicateur.PeriodeMesure;
import com.qualiapproche.planification.pilotage.indicateur.PeriodeMesureRepository;
import com.qualiapproche.planification.pilotage.objectif.Objectif;
import com.qualiapproche.planification.pilotage.objectif.ObjectifRepository;
import com.qualiapproche.planification.pilotage.parametrage.CodesPilotage;
import com.qualiapproche.planification.pilotage.resultat.ResultatMesure;
import com.qualiapproche.planification.pilotage.resultat.ResultatMesureRepository;
import com.qualiapproche.planification.pilotage.resultat.StatutResultat;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Les règles d'alerte propres au pilotage, sur les indicateurs suivis des exercices ouverts :
 *
 * <ul>
 *   <li><b>AL-01</b> — au-delà du seuil critique depuis {@code seuil} périodes validées consécutives ;</li>
 *   <li><b>AL-02</b> — {@code seuil} dégradations consécutives ;</li>
 *   <li><b>AL-03</b> — mesure non validée {@code seuil} jours après son échéance ; Élevé au-delà de
 *       15 jours ;</li>
 *   <li><b>AL-09</b> — résultat soumis attendant la décision du pilote depuis {@code seuil} jours.</li>
 * </ul>
 */
@Component
@RequiredArgsConstructor
public class AlertesDesIndicateurs implements SourceDAlertes {

    static final String AL_01 = "AL-01";
    static final String AL_02 = "AL-02";
    static final String AL_03 = "AL-03";
    static final String AL_09 = "AL-09";
    /** Au-delà, une mesure en retard passe au niveau Élevé (paramétrage de la maquette). */
    static final int RETARD_ELEVE_JOURS = 15;

    private final ObjectifRepository objectifs;
    private final ExerciceRepository exercices;
    private final IndicateurRepository indicateurs;
    private final EvaluationIndicateurRepository evaluations;
    private final PeriodeMesureRepository periodes;
    private final ResultatMesureRepository resultats;

    @Override
    public Set<String> regles() {
        return Set.of(AL_01, AL_02, AL_03, AL_09);
    }

    @Override
    public List<Candidat> candidats(Contexte c) {
        List<Indicateur> suivis = suivis(c);
        if (suivis.isEmpty()) {
            return List.of();
        }
        List<UUID> ids = suivis.stream().map(Indicateur::getId).toList();
        List<Candidat> candidats = new ArrayList<>();

        Map<UUID, EvaluationIndicateur> derniere = evaluations.findAllByIndicateurIdInOrderByDateDebutAsc(ids).stream()
                .collect(Collectors.toMap(EvaluationIndicateur::getIndicateurId, Function.identity(), (a, b) -> b));
        Map<UUID, List<PeriodeMesure>> periodesParIndicateur = periodes.findAllByIndicateurIdInOrderByDateDebutAsc(ids).stream()
                .collect(Collectors.groupingBy(PeriodeMesure::getIndicateurId));
        Set<UUID> validees = resultats.findAllByIndicateurIdInAndStatutIn(ids, StatutResultat.COMPTES).stream()
                .map(ResultatMesure::getPeriodeMesureId).collect(Collectors.toSet());

        for (Indicateur indicateur : suivis) {
            EvaluationIndicateur e = derniere.get(indicateur.getId());
            if (e != null && c.active(AL_01) && CodesPilotage.NON_ATTEINT.equals(e.getStatut())
                    && e.getPeriodesSousSeuil() >= c.seuil(AL_01)) {
                candidats.add(new Candidat(AL_01, ObjetCible.INDICATEUR, indicateur.getId(), indicateur.getCode()
                        + " au-delà du seuil critique depuis " + periodes(e.getPeriodesSousSeuil()) + " : une NC est recommandée."));
            }
            if (e != null && c.active(AL_02) && e.getDegradationsConsecutives() >= c.seuil(AL_02)) {
                candidats.add(new Candidat(AL_02, ObjetCible.INDICATEUR, indicateur.getId(), indicateur.getCode()
                        + " se dégrade depuis " + periodes(e.getDegradationsConsecutives()) + " consécutives."));
            }
            if (c.active(AL_03)) {
                for (PeriodeMesure p : periodesParIndicateur.getOrDefault(indicateur.getId(), List.of())) {
                    long retard = ChronoUnit.DAYS.between(p.getDateEcheance(), c.aujourdhui());
                    if (retard > c.seuil(AL_03) && !validees.contains(p.getId())) {
                        candidats.add(new Candidat(AL_03, ObjetCible.PERIODE_MESURE, p.getId(),
                                indicateur.getCode() + " : mesure de « " + p.getLibelle() + " » non validée, échéance dépassée de "
                                        + jours(retard) + ".", retard > RETARD_ELEVE_JOURS ? CodesPilotage.ELEVE : null));
                    }
                }
            }
        }

        if (c.active(AL_09)) {
            Map<UUID, Indicateur> parId = suivis.stream().collect(Collectors.toMap(Indicateur::getId, Function.identity()));
            for (ResultatMesure r : resultats.findAllByIndicateurIdInAndStatutIn(ids, StatutResultat.EN_ATTENTE)) {
                // Double validation : l'attente de l'autorité court depuis la validation du pilote.
                boolean aConfirmer = r.getStatut() == StatutResultat.A_CONFIRMER;
                LocalDateTime depuis = aConfirmer ? r.getDateValidation() : r.getDateSoumission();
                long attente = depuis == null ? 0 : ChronoUnit.DAYS.between(depuis.toLocalDate(), c.aujourdhui());
                if (attente >= c.seuil(AL_09)) {
                    candidats.add(new Candidat(AL_09, ObjetCible.RESULTAT_MESURE, r.getId(),
                            "Résultat de " + parId.get(r.getIndicateurId()).getCode()
                                    + (aConfirmer ? " en attente de confirmation" : " en attente de validation")
                                    + (attente > 0 ? " depuis " + jours(attente) : "") + "."));
                }
            }
        }
        return candidats;
    }

    /** Les indicateurs suivis du processus, sur les exercices encore ouverts. */
    private List<Indicateur> suivis(Contexte c) {
        Map<UUID, Boolean> ouvert = new HashMap<>();
        List<UUID> objectifIds = objectifs.findAllByStructureIdOrderByCodeAsc(c.structureId()).stream()
                .filter(o -> c.directionId().equals(o.getDirectionId()) && o.isActif())
                .filter(o -> ouvert.computeIfAbsent(o.getExerciceId(), id -> exercices.findById(id)
                        .map(Exercice::getStatut).map(s -> s == StatutExercice.OUVERT).orElse(false)))
                .map(Objectif::getId)
                .toList();
        if (objectifIds.isEmpty()) {
            return List.of();
        }
        return indicateurs.findAllByObjectifIdInOrderByCodeAsc(objectifIds).stream().filter(Indicateur::isActif).toList();
    }

    private static String periodes(int n) {
        return n + (n > 1 ? " périodes" : " période");
    }

    private static String jours(long n) {
        return n + (n > 1 ? " jours" : " jour");
    }
}
