package com.qualiapproche.planification.pilotage.tableaudebord;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.planification.pilotage.alerte.AlerteService;
import com.qualiapproche.planification.pilotage.calcul.CalculDeLaPerformance;
import com.qualiapproche.planification.pilotage.calcul.EvaluationIndicateur;
import com.qualiapproche.planification.pilotage.calcul.EvaluationIndicateurRepository;
import com.qualiapproche.planification.pilotage.calcul.Fenetre;
import com.qualiapproche.planification.pilotage.calcul.SituationDuProcessus;
import com.qualiapproche.planification.pilotage.calcul.TypeFenetre;
import com.qualiapproche.planification.pilotage.exercice.Exercice;
import com.qualiapproche.planification.pilotage.exercice.ExerciceRepository;
import com.qualiapproche.planification.pilotage.exercice.ExerciceService;
import com.qualiapproche.planification.pilotage.exercice.StatutExercice;
import com.qualiapproche.planification.pilotage.indicateur.Indicateur;
import com.qualiapproche.planification.pilotage.indicateur.IndicateurService;
import com.qualiapproche.planification.pilotage.objectif.Objectif;
import com.qualiapproche.planification.pilotage.parametrage.CodesPilotage;
import com.qualiapproche.planification.pilotage.parametrage.NiveauQualification;
import com.qualiapproche.planification.pilotage.parametrage.NiveauQualificationRepository;
import com.qualiapproche.planification.pilotage.parametrage.UniteMesure;
import com.qualiapproche.planification.pilotage.parametrage.UniteMesureRepository;
import com.qualiapproche.planification.pilotage.processus.ProcessusService;
import com.qualiapproche.planification.pilotage.reglages.ReglagesPilotage;
import com.qualiapproche.planification.pilotage.reglages.ReglagesPilotageRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Le tableau de bord d'un processus (UC-02), le détail de son indice (UC-03) et les évaluations
 * d'un indicateur (UC-05).
 *
 * <p>Calculé à la lecture, à partir des évaluations d'indicateurs que tient le moteur : un
 * changement des points d'un statut se voit aussitôt. Les mêmes règles que le moteur s'appliquent
 * ({@link SituationDuProcessus}).</p>
 */
@Service
@RequiredArgsConstructor
public class TableauDeBordService {

    static final String FORMULE = "Indice = Σ(poids × points) / Σ poids, sur les indicateurs mesurés";

    private final SituationDuProcessus situations;
    private final ProcessusService processus;
    private final ExerciceRepository exercicesLus;
    private final ExerciceService exercices;
    private final NiveauQualificationRepository niveaux;
    private final ReglagesPilotageRepository reglages;
    private final UniteMesureRepository unites;
    private final IndicateurService indicateurs;
    private final EvaluationIndicateurRepository evaluations;
    private final AlerteService alertes;

    /** Les fenêtres commencées de l'exercice : le sélecteur « Période de suivi ». */
    @Transactional(readOnly = true)
    public List<FenetreDto> fenetres(UUID processusId, UUID exerciceId) {
        processus.exigerAcces(processusId);
        Exercice exercice = exerciceOuDefaut(exerciceId);
        return commencees(exercice).stream().map(FenetreDto::de).toList();
    }

    @Transactional(readOnly = true)
    public TableauDeBordDto tableauDeBord(UUID processusId, UUID exerciceId, String cle) {
        var identite = processus.identite(processusId);
        UUID directionId = DirectionCourante.exiger();
        Exercice exercice = exerciceOuDefaut(exerciceId);
        Fenetre fenetre = fenetre(exercice, cle);
        SituationDuProcessus.Donnees donnees = situations.charger(processusId, exercice, directionId);
        LocalDate aujourdhui = LocalDate.now();
        SituationDuProcessus.Situation s = SituationDuProcessus.calculer(donnees, fenetre, aujourdhui);

        Map<String, StatutDto> statuts = statuts(directionId);
        ReglagesPilotage r = reglages.findByDirectionId(directionId).orElseGet(ReglagesPilotage::parDefaut);
        Map<UUID, String> symboles = unites.findAllByDirectionId(directionId, Sort.unsorted()).stream()
                .collect(Collectors.toMap(UniteMesure::getId, UniteMesure::getSymbole));
        Map<UUID, String> codesObjectifs = donnees.objectifs().stream().collect(Collectors.toMap(Objectif::getId, Objectif::getCode));

        List<TableauDeBordDto.ObjectifSituation> objectifs = s.objectifs().stream()
                .map(o -> new TableauDeBordDto.ObjectifSituation(o.objectif().getId(), o.objectif().getCode(),
                        o.objectif().getIntitule(), statuts.get(o.agregat().statut()), o.agregat().score(),
                        o.agregat().mesurePartielle(), o.indicateurs().size(), o.agregat().nbMesures()))
                .toList();
        List<TableauDeBordDto.IndicateurSituation> lignes = s.indicateurs().stream()
                .map(l -> ligne(l, statuts, symboles, codesObjectifs))
                .toList();
        List<TableauDeBordDto.PointDIndice> courbe = commencees(exercice).stream()
                .filter(f -> f.type() == TypeFenetre.MOIS && !f.fin().isAfter(fenetre.fin()))
                .map(f -> {
                    SituationDuProcessus.Situation mois = SituationDuProcessus.calculer(donnees, f, aujourdhui);
                    return new TableauDeBordDto.PointDIndice(f.libelle(), f.fin(), mois.indice(), mois.agregat().couverture());
                })
                .toList();
        List<TableauDeBordDto.Serie> series = s.indicateurs().stream()
                .map(l -> new TableauDeBordDto.Serie(l.indicateur().getId(), l.indicateur().getCode(),
                        donnees.periodesParIndicateur().getOrDefault(l.indicateur().getId(), List.of()).stream()
                                .filter(p -> !p.getDateFin().isAfter(fenetre.fin()))
                                .map(p -> donnees.evaluationParPeriode().get(p.getId()))
                                .filter(Objects::nonNull)
                                .map(e -> new TableauDeBordDto.PointDeSerie(e.getDateDebut(), e.getDateFin(), e.getValeur(), e.getStatut()))
                                .toList()))
                .toList();

        return new TableauDeBordDto(identite, exercice.getId(), exercice.getLibelle(), FenetreDto.de(fenetre),
                s.indice(), couleur(s.indice(), r), s.agregat().couverture(), donnees.couvertureMinimalePct(),
                s.agregat().mesurePartielle(),
                new TableauDeBordDto.Synthese(s.objectifs().size(), s.nbObjectifsAtteints(), s.indicateurs().size(),
                        s.agregat().nbAtteints(), s.nbMesuresEnRetard()),
                alertes.duProcessus(processusId, false), objectifs, lignes, courbe, series);
    }

    /** Le panneau « Calcul de l'indice » : chaque indicateur attendu, son poids, ses points, ou « exclu ». */
    @Transactional(readOnly = true)
    public DetailIndiceDto detailIndice(UUID processusId, UUID exerciceId, String cle) {
        processus.exigerAcces(processusId);
        UUID directionId = DirectionCourante.exiger();
        Exercice exercice = exerciceOuDefaut(exerciceId);
        Fenetre fenetre = fenetre(exercice, cle);
        SituationDuProcessus.Donnees donnees = situations.charger(processusId, exercice, directionId);
        SituationDuProcessus.Situation s = SituationDuProcessus.calculer(donnees, fenetre, LocalDate.now());
        Map<String, StatutDto> statuts = statuts(directionId);

        List<DetailIndiceDto.Ligne> lignes = s.indicateurs().stream()
                .map(l -> {
                    CalculDeLaPerformance.Niveau niveau = donnees.niveaux().get(l.statut());
                    boolean exclu = niveau == null || !niveau.inclusDansIndice();
                    return new DetailIndiceDto.Ligne(l.indicateur().getId(), l.indicateur().getCode(),
                            l.indicateur().getIntitule(), l.indicateur().getPoids(), statuts.get(l.statut()),
                            exclu ? null : niveau.points(), exclu);
                })
                .toList();
        return new DetailIndiceDto(FenetreDto.de(fenetre), s.indice(), s.agregat().couverture(),
                donnees.couvertureMinimalePct(), FORMULE, lignes);
    }

    /** Les évaluations d'un indicateur, période par période : les tuiles et la courbe de sa fiche. */
    @Transactional(readOnly = true)
    public List<EvaluationDto> evaluations(UUID indicateurId) {
        Indicateur indicateur = indicateurs.deLaDirection(indicateurId);
        processus.exigerAcces(indicateur.getStructureId());
        Map<String, StatutDto> statuts = statuts(indicateur.getDirectionId());
        return evaluations.findAllByIndicateurIdOrderByDateDebutAsc(indicateurId).stream()
                .map(e -> new EvaluationDto(e.getPeriodeMesureId(), e.getDateDebut(), e.getDateFin(), e.getValeur(),
                        e.getEcart(), e.getTauxAtteinte(), e.getTendance(),
                        CalculDeLaPerformance.estUneProgression(e.getTendance(), indicateur.getSens()),
                        statuts.get(e.getStatut()), e.getPeriodesSousSeuil(), e.getDegradationsConsecutives()))
                .toList();
    }

    /** VERT, ORANGE ou ROUGE selon les seuils de la jauge ; rien sans indice. */
    static String couleur(BigDecimal indice, ReglagesPilotage r) {
        if (indice == null) {
            return null;
        }
        if (indice.compareTo(BigDecimal.valueOf(r.getSeuilIndiceVert())) >= 0) {
            return "VERT";
        }
        return indice.compareTo(BigDecimal.valueOf(r.getSeuilIndiceOrange())) >= 0 ? "ORANGE" : "ROUGE";
    }

    /**
     * La fenêtre demandée, ou par défaut le dernier mois terminé de l'exercice — le premier mois si
     * aucun ne l'est encore (UC-01, étape 4 : « la dernière période échue »).
     */
    static Fenetre fenetre(Exercice exercice, String cle) {
        List<Fenetre> toutes = Fenetre.de(exercice.getDateDebut(), exercice.getDateFin(), exercice.getAnnee());
        if (cle != null && !cle.isBlank()) {
            return toutes.stream().filter(f -> f.cle().equals(cle)).findFirst()
                    .orElseThrow(() -> new BusinessException("Période de suivi inconnue pour cet exercice : " + cle,
                            HttpStatus.BAD_REQUEST));
        }
        LocalDate aujourdhui = LocalDate.now();
        List<Fenetre> mois = toutes.stream().filter(f -> f.type() == TypeFenetre.MOIS).toList();
        return mois.stream().filter(f -> f.fin().isBefore(aujourdhui)).reduce((a, b) -> b).orElse(mois.get(0));
    }

    private static List<Fenetre> commencees(Exercice exercice) {
        LocalDate aujourdhui = LocalDate.now();
        return Fenetre.de(exercice.getDateDebut(), exercice.getDateFin(), exercice.getAnnee()).stream()
                .filter(f -> !f.debut().isAfter(aujourdhui))
                .toList();
    }

    /** L'exercice demandé, ou le plus récent des exercices ouverts de la direction, à défaut le plus récent. */
    private Exercice exerciceOuDefaut(UUID exerciceId) {
        if (exerciceId != null) {
            return exercices.deLaDirection(exerciceId);
        }
        List<Exercice> tous = exercicesLus.findAllByDirectionIdOrderByAnneeDesc(DirectionCourante.exiger());
        return tous.stream().filter(e -> e.getStatut() == StatutExercice.OUVERT).findFirst()
                .or(() -> tous.stream().findFirst())
                .orElseThrow(() -> new BusinessException("Aucun exercice de pilotage n'est ouvert : le tableau de bord"
                        + " attend son paramétrage.", HttpStatus.NOT_FOUND));
    }

    private Map<String, StatutDto> statuts(UUID directionId) {
        Map<String, StatutDto> parCode = niveaux.findAllByDirectionId(directionId, Sort.by("ordre")).stream()
                .collect(Collectors.toMap(NiveauQualification::getCode,
                        n -> new StatutDto(n.getCode(), n.getLibelle(), n.getCouleur()), (a, b) -> a));
        for (String code : List.of(CodesPilotage.ATTEINT, CodesPilotage.VIGILANCE, CodesPilotage.NON_ATTEINT,
                CodesPilotage.NON_RENSEIGNE)) {
            parCode.putIfAbsent(code, new StatutDto(code, code, null));
        }
        return parCode;
    }

    private static TableauDeBordDto.IndicateurSituation ligne(SituationDuProcessus.LigneIndicateur l,
                                                              Map<String, StatutDto> statuts, Map<UUID, String> symboles,
                                                              Map<UUID, String> codesObjectifs) {
        Indicateur i = l.indicateur();
        EvaluationIndicateur e = l.evaluation();
        return new TableauDeBordDto.IndicateurSituation(i.getId(), i.getCode(), i.getIntitule(),
                codesObjectifs.get(i.getObjectifId()), symboles.get(i.getUniteMesureId()), i.getSens(), i.getPoids(),
                i.getCible(), i.getSeuilCritique(), l.periodeRetenue().getLibelle(), l.periodeRetenue().getDateFin(),
                e == null ? null : e.getValeur(), e == null ? null : e.getEcart(), e == null ? null : e.getTauxAtteinte(),
                e == null ? null : e.getTendance(),
                e == null ? null : CalculDeLaPerformance.estUneProgression(e.getTendance(), i.getSens()),
                statuts.get(l.statut()));
    }
}
