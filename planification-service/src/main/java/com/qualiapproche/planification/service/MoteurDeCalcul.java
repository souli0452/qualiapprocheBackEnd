package com.qualiapproche.planification.service;

import com.qualiapproche.planification.dto.Fenetre;
import com.qualiapproche.planification.entities.EvaluationIndicateur;
import com.qualiapproche.planification.entities.EvaluationObjectif;
import com.qualiapproche.planification.entities.Exercice;
import com.qualiapproche.planification.entities.Indicateur;
import com.qualiapproche.planification.entities.InstantanePerformance;
import com.qualiapproche.planification.entities.Objectif;
import com.qualiapproche.planification.entities.PeriodeMesure;
import com.qualiapproche.planification.entities.ReglagesPilotage;
import com.qualiapproche.planification.entities.ResultatMesure;
import com.qualiapproche.planification.enumeration.StatutExercice;
import com.qualiapproche.planification.enumeration.StatutResultat;
import com.qualiapproche.planification.repository.EvaluationIndicateurRepository;
import com.qualiapproche.planification.repository.EvaluationObjectifRepository;
import com.qualiapproche.planification.repository.ExerciceRepository;
import com.qualiapproche.planification.repository.IndicateurRepository;
import com.qualiapproche.planification.repository.InstantanePerformanceRepository;
import com.qualiapproche.planification.repository.ObjectifRepository;
import com.qualiapproche.planification.repository.PeriodeMesureRepository;
import com.qualiapproche.planification.repository.ReglagesPilotageRepository;
import com.qualiapproche.planification.repository.ResultatMesureRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Le moteur de calcul (UC-23) : tient à jour les évaluations des indicateurs, puis les états des
 * objectifs et l'indice du processus pour chaque fenêtre de l'exercice.
 *
 * <p>Déclenché par la validation d'un résultat, la modification d'un indicateur (cible, seuil,
 * sens, pondération) et celle des réglages ou des points des statuts. Il travaille dans la
 * transaction de l'acte qui le déclenche, et reçoit la direction en paramètre : une validation
 * peut arriver par le courtier, sans jeton.</p>
 *
 * <p>Chaque calcul d'un processus se termine par la détection de ses alertes (UC-24).</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MoteurDeCalcul {

    private final IndicateurRepository indicateurs;
    private final ObjectifRepository objectifs;
    private final ExerciceRepository exercices;
    private final PeriodeMesureRepository periodes;
    private final ResultatMesureRepository resultats;
    private final EvaluationIndicateurRepository evaluations;
    private final EvaluationObjectifRepository evaluationsObjectifs;
    private final InstantanePerformanceRepository instantanes;
    private final ReglagesPilotageRepository reglages;
    private final SituationDuProcessus situation;
    private final MoteurDAlertes alertes;
    private final VerrouDuProcessus verrou;

    /** Recalcule un indicateur, puis son processus. */
    @Transactional
    public void recalculerIndicateur(UUID indicateurId) {
        indicateurs.findById(indicateurId).ifPresent(indicateur -> {
            evaluer(indicateur, seuilTendance(indicateur.getDirectionId()));
            objectifs.findById(indicateur.getObjectifId())
                    .ifPresent(o -> recalculerProcessus(o.getStructureId(), o.getExerciceId(), indicateur.getDirectionId()));
        });
    }

    /**
     * Recalcule toute la direction : après un changement des réglages (seuil de tendance, couverture)
     * ou des points des statuts. Seuls les processus d'exercices ouverts sont repris.
     */
    @Transactional
    public void recalculerDirection(UUID directionId) {
        BigDecimal tendance = seuilTendance(directionId);
        Set<ProcessusDeLExercice> processus = new LinkedHashSet<>();
        List<Objectif> ouverts = new ArrayList<>();
        for (Objectif objectif : objectifs.findAllByDirectionIdAndActifTrue(directionId)) {
            boolean ouvert = exercices.findById(objectif.getExerciceId())
                    .map(e -> e.getStatut() == StatutExercice.OUVERT)
                    .orElse(false);
            if (ouvert) {
                ouverts.add(objectif);
                processus.add(new ProcessusDeLExercice(objectif.getStructureId(), objectif.getExerciceId()));
            }
        }
        // Tous les verrous d'abord, toujours dans le même ordre : deux recalculs de la direction, ou
        // l'un et une validation, ne s'attendent jamais l'un l'autre en croix.
        processus.stream().map(ProcessusDeLExercice::structureId).distinct()
                .sorted(Comparator.comparingLong(VerrouDuProcessus::cle))
                .forEach(verrou::prendre);
        for (Objectif objectif : ouverts) {
            indicateurs.findAllByObjectifIdOrderByCodeAsc(objectif.getId()).forEach(i -> evaluer(i, tendance));
        }
        processus.forEach(p -> recalculerProcessus(p.structureId(), p.exerciceId(), directionId));
        log.info("Pilotage recalculé pour la direction {} : {} processus.", directionId, processus.size());
    }

    /**
     * Photographie toutes les fenêtres commencées de l'exercice : objectifs et indice du processus.
     * Un seul calcul à la fois par processus ({@link VerrouDuProcessus}) : il efface puis réécrit.
     */
    @Transactional
    public void recalculerProcessus(UUID structureId, UUID exerciceId, UUID directionId) {
        verrou.prendre(structureId);
        Exercice exercice = exercices.findById(exerciceId).orElse(null);
        if (exercice == null) {
            return;
        }
        SituationDuProcessus.Donnees donnees = situation.charger(structureId, exercice, directionId);
        LocalDate aujourdhui = LocalDate.now();
        LocalDateTime maintenant = LocalDateTime.now();

        evaluationsObjectifs.supprimerDesObjectifs(donnees.objectifs().stream().map(Objectif::getId).toList());
        instantanes.supprimerDuProcessus(structureId, exerciceId);
        evaluationsObjectifs.flush();

        List<EvaluationObjectif> etats = new ArrayList<>();
        List<InstantanePerformance> photos = new ArrayList<>();
        for (Fenetre fenetre : Fenetre.de(exercice.getDateDebut(), exercice.getDateFin(), exercice.getAnnee())) {
            if (fenetre.debut().isAfter(aujourdhui)) {
                continue;
            }
            SituationDuProcessus.Situation s = SituationDuProcessus.calculer(donnees, fenetre, aujourdhui);
            for (SituationDuProcessus.LigneObjectif o : s.objectifs()) {
                EvaluationObjectif etat = EvaluationObjectif.builder().objectifId(o.objectif().getId())
                        .dateDebut(fenetre.debut()).dateFin(fenetre.fin()).statut(o.agregat().statut())
                        .score(o.agregat().score()).nbIndicateursMesures(o.agregat().nbMesures())
                        .mesurePartielle(o.agregat().mesurePartielle()).calculeLe(maintenant).build();
                etat.setDirectionId(directionId);
                etats.add(etat);
            }
            InstantanePerformance photo = InstantanePerformance.builder().structureId(structureId).exerciceId(exerciceId)
                    .dateDebut(fenetre.debut()).dateFin(fenetre.fin()).indice(s.indice())
                    .couverturePct(s.agregat().couverture()).nbObjectifs(s.objectifs().size())
                    .nbObjectifsAtteints(s.nbObjectifsAtteints()).nbIndicateurs(s.indicateurs().size())
                    .nbIndicateursAtteints(s.agregat().nbAtteints()).nbMesuresEnRetard(s.nbMesuresEnRetard())
                    .calculeLe(maintenant).build();
            photo.setDirectionId(directionId);
            photos.add(photo);
        }
        evaluationsObjectifs.saveAll(etats);
        instantanes.saveAll(photos);
        // Le calcul fait, les alertes du processus sont remises en accord avec lui (UC-23, étape 4).
        alertes.detecter(structureId, directionId);
    }

    /** Recalcule la série d'un indicateur : une évaluation par période qui porte un résultat validé. */
    void evaluer(Indicateur indicateur, BigDecimal seuilTendancePct) {
        verrou.prendre(indicateur.getStructureId());
        evaluations.supprimerDeLIndicateur(indicateur.getId());
        evaluations.flush();

        Map<UUID, ResultatMesure> valides = resultats.findAllByIndicateurIdInAndStatutIn(List.of(indicateur.getId()),
                        StatutResultat.COMPTES).stream()
                .collect(Collectors.toMap(ResultatMesure::getPeriodeMesureId, Function.identity(), (a, b) -> b));
        List<PeriodeMesure> mesurees = periodes.findAllByIndicateurIdOrderByDateDebutAsc(indicateur.getId()).stream()
                .filter(p -> valides.containsKey(p.getId()))
                .toList();
        List<CalculDeLaPerformance.Evaluation> serie = CalculDeLaPerformance.evaluerSerie(
                mesurees.stream().map(p -> valides.get(p.getId()).getValeur()).toList(),
                indicateur.getCible(), indicateur.getSeuilCritique(), indicateur.getSens(), seuilTendancePct);

        LocalDateTime maintenant = LocalDateTime.now();
        List<EvaluationIndicateur> lignes = new ArrayList<>();
        for (int i = 0; i < mesurees.size(); i++) {
            PeriodeMesure periode = mesurees.get(i);
            CalculDeLaPerformance.Evaluation e = serie.get(i);
            EvaluationIndicateur ligne = EvaluationIndicateur.builder().indicateurId(indicateur.getId())
                    .periodeMesureId(periode.getId()).structureId(indicateur.getStructureId())
                    .dateDebut(periode.getDateDebut()).dateFin(periode.getDateFin()).statut(e.statut())
                    .valeur(valides.get(periode.getId()).getValeur()).ecart(e.ecart()).tauxAtteinte(e.tauxAtteinte())
                    .tendance(e.tendance()).periodesSousSeuil(e.periodesSousSeuil())
                    .degradationsConsecutives(e.degradationsConsecutives()).calculeLe(maintenant).build();
            ligne.setDirectionId(indicateur.getDirectionId());
            lignes.add(ligne);
        }
        evaluations.saveAll(lignes);
    }

    private record ProcessusDeLExercice(UUID structureId, UUID exerciceId) {
    }

    private BigDecimal seuilTendance(UUID directionId) {
        return reglages.findByDirectionId(directionId).map(ReglagesPilotage::getSeuilTendancePct)
                .orElse(ReglagesPilotage.TENDANCE_PAR_DEFAUT);
    }
}
