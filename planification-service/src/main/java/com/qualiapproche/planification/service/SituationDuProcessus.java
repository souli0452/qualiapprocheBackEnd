package com.qualiapproche.planification.service;

import com.qualiapproche.planification.dto.Fenetre;
import com.qualiapproche.planification.entities.EvaluationIndicateur;
import com.qualiapproche.planification.entities.Exercice;
import com.qualiapproche.planification.entities.Indicateur;
import com.qualiapproche.planification.entities.NiveauQualification;
import com.qualiapproche.planification.entities.Objectif;
import com.qualiapproche.planification.entities.PeriodeMesure;
import com.qualiapproche.planification.entities.ReglagesPilotage;
import com.qualiapproche.planification.entities.ResultatMesure;
import com.qualiapproche.planification.enumeration.StatutResultat;
import com.qualiapproche.planification.repository.EvaluationIndicateurRepository;
import com.qualiapproche.planification.repository.IndicateurRepository;
import com.qualiapproche.planification.repository.NiveauQualificationRepository;
import com.qualiapproche.planification.repository.ObjectifRepository;
import com.qualiapproche.planification.repository.PeriodeMesureRepository;
import com.qualiapproche.planification.repository.ReglagesPilotageRepository;
import com.qualiapproche.planification.repository.ResultatMesureRepository;
import com.qualiapproche.planification.utils.CodesPilotage;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * La situation d'un processus pour une fenêtre de suivi : ce que lisent le tableau de bord et le
 * moteur de calcul, calculé de la même façon pour les deux.
 *
 * <p><b>Quelle mesure pour quelle fenêtre.</b> Pour chaque indicateur, la mesure retenue est celle
 * de sa dernière période terminée à la fin de la fenêtre : un indicateur trimestriel vu sur le mois
 * de novembre est lu sur son troisième trimestre. Pour la fenêtre en cours, « terminée » s'entend
 * aussi au jour du calcul : le trimestre ou l'exercice qui court encore ne se saisit pas (une
 * période qui finit aujourd'hui, si — comme à la saisie), et le retenir afficherait « non
 * renseigné » ce qui ne peut pas encore l'être ; on lit la dernière période échue. Un indicateur
 * dont aucune période n'est encore terminée n'est pas attendu ; une période retenue sans résultat
 * validé est « non renseignée ».</p>
 *
 * <p>Les données se chargent une fois ({@link #charger}) ; le calcul d'une fenêtre se fait ensuite
 * en mémoire ({@link #calculer}), ce qui permet de parcourir toutes les fenêtres d'un exercice.</p>
 */
@Component
@RequiredArgsConstructor
public class SituationDuProcessus {

    private final ObjectifRepository objectifs;
    private final IndicateurRepository indicateurs;
    private final PeriodeMesureRepository periodes;
    private final EvaluationIndicateurRepository evaluations;
    private final ResultatMesureRepository resultats;
    private final NiveauQualificationRepository niveaux;
    private final ReglagesPilotageRepository reglages;

    /** Ce qu'il faut savoir d'un processus et de son exercice pour en calculer la situation. */
    public record Donnees(UUID structureId, Exercice exercice, List<Objectif> objectifs, List<Indicateur> indicateurs,
                          Map<UUID, List<PeriodeMesure>> periodesParIndicateur,
                          Map<UUID, EvaluationIndicateur> evaluationParPeriode, Set<UUID> periodesValidees,
                          Map<String, CalculDeLaPerformance.Niveau> niveaux, int couvertureMinimalePct) {
    }

    /** Un indicateur attendu dans la fenêtre, et ce qu'on en sait. */
    public record LigneIndicateur(Indicateur indicateur, PeriodeMesure periodeRetenue, EvaluationIndicateur evaluation,
                                  String statut) {
    }

    public record LigneObjectif(Objectif objectif, List<LigneIndicateur> indicateurs, CalculDeLaPerformance.Agregat agregat) {
    }

    public record Situation(Fenetre fenetre, List<LigneObjectif> objectifs, List<LigneIndicateur> indicateurs,
                            CalculDeLaPerformance.Agregat agregat, BigDecimal indice, int nbObjectifsAtteints,
                            int nbMesuresEnRetard) {
    }

    /** Charge le processus pour un exercice, dans la direction donnée — explicite, faute de jeton dans un rappel. */
    public Donnees charger(UUID structureId, Exercice exercice, UUID directionId) {
        List<Objectif> suivis = objectifs.findAllByStructureIdAndExerciceIdOrderByCodeAsc(structureId, exercice.getId()).stream()
                .filter(o -> directionId.equals(o.getDirectionId()) && o.isActif())
                .toList();
        List<Indicateur> leurs = suivis.isEmpty() ? List.of()
                : indicateurs.findAllByObjectifIdInOrderByCodeAsc(suivis.stream().map(Objectif::getId).toList());
        List<UUID> ids = leurs.stream().map(Indicateur::getId).toList();

        Map<UUID, List<PeriodeMesure>> parIndicateur = ids.isEmpty() ? Map.of()
                : periodes.findAllByIndicateurIdInOrderByDateDebutAsc(ids).stream()
                .collect(Collectors.groupingBy(PeriodeMesure::getIndicateurId));
        Map<UUID, EvaluationIndicateur> evaluationParPeriode = ids.isEmpty() ? Map.of()
                : evaluations.findAllByIndicateurIdInOrderByDateDebutAsc(ids).stream()
                .collect(Collectors.toMap(EvaluationIndicateur::getPeriodeMesureId, Function.identity(), (a, b) -> b));
        Set<UUID> validees = ids.isEmpty() ? Set.of()
                : resultats.findAllByIndicateurIdInAndStatutIn(ids, StatutResultat.COMPTES).stream()
                .map(ResultatMesure::getPeriodeMesureId).collect(Collectors.toSet());

        int couverture = reglages.findByDirectionId(directionId)
                .map(ReglagesPilotage::getCouvertureMinimalePct).orElse(ReglagesPilotage.COUVERTURE_PAR_DEFAUT);
        return new Donnees(structureId, exercice, suivis, leurs, parIndicateur, evaluationParPeriode, validees,
                niveauxDe(directionId), couverture);
    }

    /** Les points, l'inclusion et le rang des statuts de la direction ; les valeurs livrées à défaut. */
    public Map<String, CalculDeLaPerformance.Niveau> niveauxDe(UUID directionId) {
        Map<String, CalculDeLaPerformance.Niveau> parCode = new HashMap<>(CalculDeLaPerformance.NIVEAUX_PAR_DEFAUT);
        for (NiveauQualification n : niveaux.findAllByDirectionId(directionId, Sort.unsorted())) {
            parCode.put(n.getCode(), new CalculDeLaPerformance.Niveau(n.getPoints(), n.isInclusDansIndice(), n.getRangGravite()));
        }
        return parCode;
    }

    /** La situation du processus pour une fenêtre, au jour donné (pour les mesures en retard). */
    public static Situation calculer(Donnees d, Fenetre fenetre, LocalDate aujourdhui) {
        List<LigneObjectif> lignesObjectifs = new ArrayList<>();
        List<LigneIndicateur> toutes = new ArrayList<>();
        int enRetard = 0;
        Map<UUID, List<Indicateur>> parObjectif = d.indicateurs().stream().collect(Collectors.groupingBy(Indicateur::getObjectifId));
        // Terminée à la fin de la fenêtre, et déjà échue aujourd'hui : la fenêtre en cours ne retient pas
        // la période qui court encore.
        LocalDate borne = fenetre.fin().isAfter(aujourdhui) ? aujourdhui : fenetre.fin();

        for (Objectif objectif : d.objectifs()) {
            List<LigneIndicateur> lignes = new ArrayList<>();
            for (Indicateur indicateur : parObjectif.getOrDefault(objectif.getId(), List.of())) {
                if (!suiviDansLaFenetre(indicateur, fenetre)) {
                    continue;
                }
                List<PeriodeMesure> terminees = d.periodesParIndicateur().getOrDefault(indicateur.getId(), List.of()).stream()
                        .filter(p -> !p.getDateFin().isAfter(borne))
                        .toList();
                if (terminees.isEmpty()) {
                    continue;
                }
                PeriodeMesure retenue = terminees.get(terminees.size() - 1);
                EvaluationIndicateur evaluation = d.evaluationParPeriode().get(retenue.getId());
                lignes.add(new LigneIndicateur(indicateur, retenue, evaluation,
                        evaluation == null ? CodesPilotage.NON_RENSEIGNE : evaluation.getStatut()));
                enRetard += (int) terminees.stream()
                        .filter(p -> p.getDateEcheance().isBefore(aujourdhui) && !d.periodesValidees().contains(p.getId()))
                        .count();
            }
            lignesObjectifs.add(new LigneObjectif(objectif, lignes, CalculDeLaPerformance.agreger(contributions(lignes), d.niveaux())));
            toutes.addAll(lignes);
        }

        CalculDeLaPerformance.Agregat agregat = CalculDeLaPerformance.agreger(contributions(toutes), d.niveaux());
        int objectifsAtteints = (int) lignesObjectifs.stream()
                .filter(o -> CodesPilotage.ATTEINT.equals(o.agregat().statut()) && !o.agregat().mesurePartielle())
                .count();
        return new Situation(fenetre, Collections.unmodifiableList(lignesObjectifs), Collections.unmodifiableList(toutes),
                agregat, agregat.indice(d.couvertureMinimalePct()), objectifsAtteints, enRetard);
    }

    /** Suivi pendant la fenêtre : mis en suivi avant sa fin, et pas arrêté avant elle. */
    private static boolean suiviDansLaFenetre(Indicateur indicateur, Fenetre fenetre) {
        if (indicateur.getDateActivation() != null && indicateur.getDateActivation().isAfter(fenetre.fin())) {
            return false;
        }
        return indicateur.isActif()
                || indicateur.getDateDesactivation() != null && !indicateur.getDateDesactivation().isBefore(fenetre.fin());
    }

    private static List<CalculDeLaPerformance.Contribution> contributions(List<LigneIndicateur> lignes) {
        return lignes.stream().map(l -> new CalculDeLaPerformance.Contribution(l.indicateur().getPoids(), l.statut())).toList();
    }
}
