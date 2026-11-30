package com.qualiapproche.planification.pilotage.resultat;

import com.qualiapproche.common.dto.WorkflowSummaryDto;
import com.qualiapproche.common.dto.WorkflowValidationRequestDto;
import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.common.utils.SecurityUtils;
import com.qualiapproche.planification.pilotage.calcul.MoteurDeCalcul;
import com.qualiapproche.planification.pilotage.calcul.RegleDeCalcul;
import com.qualiapproche.planification.pilotage.exercice.Exercice;
import com.qualiapproche.planification.pilotage.exercice.ExerciceRepository;
import com.qualiapproche.planification.pilotage.exercice.ExerciceService;
import com.qualiapproche.planification.pilotage.exercice.StatutExercice;
import com.qualiapproche.planification.pilotage.indicateur.Indicateur;
import com.qualiapproche.planification.pilotage.indicateur.IndicateurRepository;
import com.qualiapproche.planification.pilotage.indicateur.IndicateurService;
import com.qualiapproche.planification.pilotage.indicateur.OrigineDonnee;
import com.qualiapproche.planification.pilotage.indicateur.PeriodeMesure;
import com.qualiapproche.planification.pilotage.indicateur.PeriodeMesureRepository;
import com.qualiapproche.planification.pilotage.journal.ActionJournal;
import com.qualiapproche.planification.pilotage.journal.Journal;
import com.qualiapproche.planification.pilotage.journal.JournalDto;
import com.qualiapproche.planification.pilotage.journal.JournalPilotageRepository;
import com.qualiapproche.planification.pilotage.objectif.Objectif;
import com.qualiapproche.planification.pilotage.objectif.ObjectifRepository;
import com.qualiapproche.planification.pilotage.parametrage.UniteMesure;
import com.qualiapproche.planification.pilotage.parametrage.UniteMesureRepository;
import com.qualiapproche.planification.pilotage.processus.ProcessusService;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Les résultats de mesure (UC-12 à UC-15) : saisis en brouillon, soumis au pilote par le circuit
 * de workflow-service, validés ou rejetés, corrigés après un rejet.
 *
 * <p><b>Qui fait quoi.</b> Saisir et soumettre : le pilote, le copilote du processus, ou le
 * responsable de la mesure de l'indicateur. Valider et rejeter : le pilote seul — le circuit,
 * ouvert dans la structure du processus, le vérifie de son côté.</p>
 *
 * <p><b>Deux chemins pour une décision.</b> Prise depuis l'espace de pilotage, elle est transmise
 * au circuit puis appliquée aussitôt ; prise depuis l'écran du circuit, elle revient par le
 * courtier ({@link #surDecisionDuCircuit}). Le second chemin trouve alors le résultat déjà décidé
 * et s'arrête.</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ResultatService {

    static final String FAMILLE = "RESULTAT_MESURE";
    static final String ENTITE = "ResultatMesure";
    private static final Set<StatutResultat> MODIFIABLES = EnumSet.of(StatutResultat.BROUILLON, StatutResultat.REJETE);

    private final ResultatMesureRepository depot;
    private final PeriodeMesureRepository periodes;
    private final IndicateurRepository indicateursLus;
    private final IndicateurService indicateurs;
    private final ObjectifRepository objectifs;
    private final ExerciceRepository exercicesLus;
    private final ExerciceService exercices;
    private final UniteMesureRepository unites;
    private final PieceJustificativeRepository piecesLues;
    private final PiecesJustificatives pieces;
    private final CircuitClient circuit;
    private final ProcessusService processus;
    private final Journal journal;
    private final JournalPilotageRepository historique;
    private final MoteurDeCalcul moteur;

    // ------------------------------------------------------------------ saisie (UC-12, UC-15)

    /** Ce que vaudrait cette valeur pour cette période, sans rien enregistrer. */
    @Transactional(readOnly = true)
    public ApercuDto apercu(UUID periodeId, BigDecimal valeur) {
        PeriodeMesure periode = periodeOuRien(periodeId);
        Indicateur indicateur = indicateurs.deLaDirection(periode.getIndicateurId());
        exigerLecture(indicateur);
        if (valeur == null) {
            throw refus("La valeur obtenue est obligatoire.");
        }
        return apercu(indicateur, valeur);
    }

    /**
     * Enregistre la valeur d'une période en brouillon ; reprend un brouillon, ou corrige un
     * résultat rejeté — l'ancienne valeur passe alors au journal.
     */
    @Transactional
    public ResultatDto saisir(UUID periodeId, ResultatSaisie saisie) {
        PeriodeMesure periode = periodeOuRien(periodeId);
        Indicateur indicateur = indicateurs.deLaDirection(periode.getIndicateurId());
        exigerSaisie(indicateur);
        if (!indicateur.isActif()) {
            throw conflit("L'indicateur " + indicateur.getCode() + " n'est plus suivi.");
        }
        if (indicateur.getOrigine() == OrigineDonnee.AUTOMATIQUE) {
            throw conflit("L'indicateur " + indicateur.getCode() + " est alimenté automatiquement : il ne se saisit pas.");
        }
        exigerExerciceOuvert(indicateur);
        if (LocalDate.now().isBefore(periode.getDateFin())) {
            throw conflit("La période « " + periode.getLibelle() + " » n'est pas échue : elle se saisit à partir du "
                    + periode.getDateFin() + ".");
        }
        if (saisie == null || saisie.valeur() == null) {
            throw refus("La valeur obtenue est obligatoire.");
        }
        verifierBornes(indicateur, saisie.valeur());

        ResultatMesure resultat = depot.findByPeriodeMesureId(periodeId).orElse(null);
        BigDecimal ancienne = null;
        if (resultat == null) {
            resultat = new ResultatMesure();
            resultat.setPeriodeMesureId(periodeId);
            resultat.setIndicateurId(indicateur.getId());
            resultat.setStructureId(indicateur.getStructureId());
        } else {
            exigerModifiable(resultat);
            ancienne = resultat.getValeur();
        }
        resultat.setValeur(saisie.valeur());
        resultat.setCommentaire(texteOuRien(saisie.commentaire()));
        resultat.setFacteursContribution(texteOuRien(saisie.facteursContribution()));
        resultat.setStatut(StatutResultat.BROUILLON);
        resultat.setSaisiParId(SecurityUtils.getAuteurId());
        resultat.setSaisiParNom(SecurityUtils.getAuteurNom());
        resultat.setDateSaisie(LocalDateTime.now());
        ResultatMesure enregistre = depot.save(resultat);

        if (ancienne == null) {
            journal.creation(objet(enregistre, indicateur));
        } else if (ancienne.compareTo(saisie.valeur()) != 0) {
            journal.action(objet(enregistre, indicateur), ActionJournal.MODIFICATION, "valeur",
                    texte(ancienne), texte(saisie.valeur()));
        }
        return versDto(enregistre, indicateur, periode);
    }

    // ------------------------------------------------------------------ soumission (UC-13)

    /** Soumet le résultat au pilote : contrôle la preuve, puis ouvre le circuit dans la structure du processus. */
    @Transactional
    public ResultatDto soumettre(UUID id) {
        ResultatMesure resultat = resultatOuRien(id);
        Indicateur indicateur = indicateurs.deLaDirection(resultat.getIndicateurId());
        PeriodeMesure periode = periodeOuRien(resultat.getPeriodeMesureId());
        exigerSaisie(indicateur);
        exigerModifiable(resultat);
        exigerExerciceOuvert(indicateur);
        if (indicateur.isPreuveObligatoire() && piecesLues.countByResultatMesureId(id) == 0) {
            throw refus("Une pièce justificative est obligatoire pour cet indicateur.");
        }

        WorkflowSummaryDto circuitOuvrable = appelerLeCircuit(() -> circuit.circuitAOuvrir(FAMILLE));
        appelerLeCircuit(() -> circuit.ouvrir(id, FAMILLE, circuitOuvrable.getId(),
                indicateur.getCode() + " · " + periode.getLibelle(), indicateur.getStructureId().toString()));

        resultat.setStatut(StatutResultat.SOUMIS);
        resultat.setDateSoumission(LocalDateTime.now());
        ResultatMesure soumis = depot.save(resultat);
        journal.action(objet(soumis, indicateur), ActionJournal.SOUMISSION, "valeur", null, texte(soumis.getValeur()));
        return versDto(soumis, indicateur, periode);
    }

    // ------------------------------------------------------------------ décision (UC-14)

    @Transactional
    public ResultatDto valider(UUID id, DecisionSaisie decision) {
        ResultatMesure resultat = aDecider(id);
        String commentaire = decision == null ? null : texteOuRien(decision.commentaire());
        appelerLeCircuit(() -> {
            circuit.valider(id, WorkflowValidationRequestDto.builder().comments(commentaire).build());
            return null;
        });
        appliquerValidation(resultat, SecurityUtils.getAuteurId(), SecurityUtils.getAuteurNom());
        return versDto(resultat);
    }

    @Transactional
    public ResultatDto rejeter(UUID id, DecisionSaisie decision) {
        String motif = decision == null ? null : texteOuRien(decision.commentaire());
        if (motif == null) {
            throw refus("Le motif du rejet est obligatoire.");
        }
        ResultatMesure resultat = aDecider(id);
        appelerLeCircuit(() -> {
            circuit.rejeter(id, WorkflowValidationRequestDto.builder().comments(motif).build());
            return null;
        });
        appliquerRejet(resultat, motif);
        return versDto(resultat);
    }

    /**
     * Une décision prise depuis l'écran du circuit, reçue par le courtier. Sans effet si le
     * résultat n'attend plus de décision : elle a déjà été appliquée par l'espace de pilotage.
     *
     * @param issue {@code APPROVED}, {@code REJECTED} ; toute autre valeur est ignorée
     */
    @Transactional
    public void surDecisionDuCircuit(UUID id, String issue, String commentaire, String auteurId, String auteurNom) {
        Optional<ResultatMesure> trouve = depot.findById(id);
        if (trouve.isEmpty()) {
            log.warn("Décision du circuit sur le résultat {} : résultat introuvable, ignorée.", id);
            return;
        }
        ResultatMesure resultat = trouve.get();
        if (resultat.getStatut() != StatutResultat.SOUMIS) {
            return;
        }
        if ("APPROVED".equalsIgnoreCase(issue)) {
            appliquerValidation(resultat, auteurId, auteurNom);
        } else if ("REJECTED".equalsIgnoreCase(issue)) {
            appliquerRejet(resultat, commentaire != null && !commentaire.isBlank() ? commentaire.strip() : "Rejeté depuis le circuit");
        }
    }

    // ------------------------------------------------------------------ pièces justificatives

    @Transactional
    public PieceDto deposer(UUID id, MultipartFile fichier) {
        ResultatMesure resultat = resultatOuRien(id);
        exigerSaisie(indicateurs.deLaDirection(resultat.getIndicateurId()));
        exigerModifiable(resultat);
        return PieceDto.de(pieces.deposer(fichier, id, resultat.getStructureId().toString()));
    }

    /** La pièce, pour la télécharger. */
    @Transactional(readOnly = true)
    public PieceJustificative piece(UUID id, UUID pieceId) {
        ResultatMesure resultat = resultatOuRien(id);
        exigerLecture(indicateurs.deLaDirection(resultat.getIndicateurId()));
        return pieceDuResultat(id, pieceId);
    }

    public InputStream contenu(PieceJustificative piece) {
        return pieces.contenu(piece);
    }

    @Transactional
    public void retirerPiece(UUID id, UUID pieceId) {
        ResultatMesure resultat = resultatOuRien(id);
        exigerSaisie(indicateurs.deLaDirection(resultat.getIndicateurId()));
        exigerModifiable(resultat);
        pieces.supprimer(List.of(pieceDuResultat(id, pieceId)));
    }

    // ------------------------------------------------------------------ lectures

    @Transactional(readOnly = true)
    public ResultatDetailDto lire(UUID id) {
        ResultatMesure resultat = resultatOuRien(id);
        exigerLecture(indicateurs.deLaDirection(resultat.getIndicateurId()));
        return new ResultatDetailDto(versDto(resultat),
                pieces.de(id).stream().map(PieceDto::de).toList(),
                historique.findAllByEntiteIdOrderByCreatedAtAsc(id).stream().map(JournalDto::de).toList());
    }

    /** Les résultats du processus dans ces états : l'onglet « À valider » lit les SOUMIS. */
    @Transactional(readOnly = true)
    public List<ResultatDto> duProcessus(UUID processusId, Collection<StatutResultat> statuts) {
        processus.exigerAcces(processusId);
        Collection<StatutResultat> retenus = statuts == null || statuts.isEmpty() ? EnumSet.allOf(StatutResultat.class) : statuts;
        return depot.findAllByDirectionIdAndStructureIdAndStatutInOrderByDateSaisieDesc(DirectionCourante.exiger(), processusId, retenus)
                .stream().map(this::versDto).toList();
    }

    /** L'historique des résultats d'un indicateur, de la plus ancienne période à la plus récente (fiche, onglet Évolution). */
    @Transactional(readOnly = true)
    public List<ResultatDto> deLIndicateur(UUID indicateurId) {
        Indicateur indicateur = indicateurs.deLaDirection(indicateurId);
        exigerLecture(indicateur);
        Map<UUID, PeriodeMesure> parId = periodes.findAllByIndicateurIdOrderByDateDebutAsc(indicateurId).stream()
                .collect(Collectors.toMap(PeriodeMesure::getId, Function.identity()));
        return depot.findAllByIndicateurIdOrderByDateSaisieAsc(indicateurId).stream()
                .filter(r -> parId.containsKey(r.getPeriodeMesureId()))
                .sorted(Comparator.comparing(r -> parId.get(r.getPeriodeMesureId()).getDateDebut()))
                .map(r -> versDto(r, indicateur, parId.get(r.getPeriodeMesureId())))
                .toList();
    }

    /**
     * L'onglet « À saisir » d'un processus : les périodes échues de ses indicateurs saisis à la main,
     * sans résultat, en brouillon ou rejetées. Le pilote et le copilote voient tout le processus ;
     * un responsable de la mesure, ses seuls indicateurs.
     */
    @Transactional(readOnly = true)
    public List<PeriodeASaisirDto> aSaisir(UUID processusId) {
        processus.exigerAcces(processusId);
        List<Indicateur> suivis = indicateursLus.findAllByDirectionIdAndStructureIdAndActifTrueOrderByCodeAsc(
                DirectionCourante.exiger(), processusId);
        if (!processus.estPiloteOuCopilote(processusId)) {
            String moi = SecurityUtils.getAuteurId();
            suivis = suivis.stream().filter(i -> Objects.equals(moi, i.getResponsableMesureId())).toList();
        }
        return periodesASaisir(suivis);
    }

    /** Les périodes à saisir de tous les indicateurs dont l'appelant est responsable de la mesure. */
    @Transactional(readOnly = true)
    public List<PeriodeASaisirDto> mesSaisies() {
        return periodesASaisir(indicateursLus.findAllByDirectionIdAndResponsableMesureIdAndActifTrueOrderByCodeAsc(
                DirectionCourante.exiger(), SecurityUtils.getAuteurId()));
    }

    // ------------------------------------------------------------------ règles

    /** Saisir : pilote ou copilote du processus, ou responsable de la mesure de l'indicateur. */
    boolean peutSaisir(Indicateur indicateur) {
        return processus.estPiloteOuCopilote(indicateur.getStructureId())
                || Objects.equals(SecurityUtils.getAuteurId(), indicateur.getResponsableMesureId());
    }

    private void exigerSaisie(Indicateur indicateur) {
        if (!peutSaisir(indicateur)) {
            throw new BusinessException("La saisie de cet indicateur est réservée au pilote, au copilote du processus"
                    + " et au responsable de la mesure.", HttpStatus.FORBIDDEN);
        }
    }

    /** Lire : qui peut ouvrir le processus, ou le responsable de la mesure. */
    private void exigerLecture(Indicateur indicateur) {
        if (!Objects.equals(SecurityUtils.getAuteurId(), indicateur.getResponsableMesureId())) {
            processus.exigerAcces(indicateur.getStructureId());
        }
    }

    private static void exigerModifiable(ResultatMesure resultat) {
        if (!MODIFIABLES.contains(resultat.getStatut())) {
            throw conflit(resultat.getStatut() == StatutResultat.SOUMIS
                    ? "Le résultat est soumis au pilote : il ne se modifie plus avant sa décision."
                    : "Le résultat est validé : il ne se modifie plus.");
        }
    }

    private void exigerExerciceOuvert(Indicateur indicateur) {
        Objectif objectif = objectifs.findById(indicateur.getObjectifId())
                .orElseThrow(() -> conflit("L'objectif de l'indicateur " + indicateur.getCode() + " est introuvable."));
        exercices.ouvert(objectif.getExerciceId());
    }

    /** Le résultat soumis d'un processus dont l'appelant est le pilote. */
    private ResultatMesure aDecider(UUID id) {
        ResultatMesure resultat = resultatOuRien(id);
        processus.exigerPilote(resultat.getStructureId());
        if (resultat.getStatut() != StatutResultat.SOUMIS) {
            throw conflit("Seul un résultat soumis se valide ou se rejette.");
        }
        return resultat;
    }

    private void verifierBornes(Indicateur indicateur, BigDecimal valeur) {
        UniteMesure unite = unites.findById(indicateur.getUniteMesureId()).orElse(null);
        if (unite == null) {
            return;
        }
        if (unite.getValeurMin() != null && valeur.compareTo(unite.getValeurMin()) < 0
                || unite.getValeurMax() != null && valeur.compareTo(unite.getValeurMax()) > 0) {
            throw refus("La valeur sort des bornes de l'unité « " + unite.getLibelle() + " » ("
                    + texte(unite.getValeurMin()) + " à " + texte(unite.getValeurMax()) + ").");
        }
    }

    private void appliquerValidation(ResultatMesure resultat, String auteurId, String auteurNom) {
        resultat.setStatut(StatutResultat.VALIDE);
        resultat.setValideParId(auteurId);
        resultat.setValideParNom(auteurNom);
        resultat.setDateValidation(LocalDateTime.now());
        resultat.setMotifRejet(null);
        ResultatMesure valide = depot.save(resultat);
        journal.action(objet(valide), ActionJournal.VALIDATION, "statut", StatutResultat.SOUMIS, StatutResultat.VALIDE);
        // Seul un résultat validé compte : le tableau de bord du processus est recalculé (UC-14, étape 3).
        moteur.recalculerIndicateur(valide.getIndicateurId());
    }

    private void appliquerRejet(ResultatMesure resultat, String motif) {
        resultat.setStatut(StatutResultat.REJETE);
        resultat.setMotifRejet(motif);
        ResultatMesure rejete = depot.save(resultat);
        journal.action(objet(rejete), ActionJournal.REJET, "motif", null, motif);
    }

    private List<PeriodeASaisirDto> periodesASaisir(List<Indicateur> suivis) {
        LocalDate aujourdhui = LocalDate.now();
        Map<UUID, Boolean> exerciceOuvert = new HashMap<>();
        List<PeriodeASaisirDto> lignes = new ArrayList<>();
        for (Indicateur indicateur : suivis) {
            if (indicateur.getOrigine() != OrigineDonnee.MANUELLE || !ouvert(indicateur, exerciceOuvert)) {
                continue;
            }
            List<PeriodeMesure> echues = periodes.findAllByIndicateurIdOrderByDateDebutAsc(indicateur.getId()).stream()
                    .filter(p -> !aujourdhui.isBefore(p.getDateFin()))
                    .toList();
            Map<UUID, ResultatMesure> resultats = depot.findAllByPeriodeMesureIdIn(
                            echues.stream().map(PeriodeMesure::getId).toList()).stream()
                    .collect(Collectors.toMap(ResultatMesure::getPeriodeMesureId, Function.identity()));
            String symbole = unites.findById(indicateur.getUniteMesureId()).map(UniteMesure::getSymbole).orElse(null);
            BigDecimal precedente = null;
            for (PeriodeMesure periode : echues) {
                ResultatMesure resultat = resultats.get(periode.getId());
                if (resultat == null || MODIFIABLES.contains(resultat.getStatut())) {
                    lignes.add(new PeriodeASaisirDto(periode.getId(), periode.getLibelle(), periode.getDateDebut(),
                            periode.getDateFin(), periode.getDateEcheance(), aujourdhui.isAfter(periode.getDateEcheance()),
                            indicateur.getId(), indicateur.getCode(), indicateur.getIntitule(), indicateur.getCible(),
                            indicateur.getSeuilCritique(), symbole, indicateur.isPreuveObligatoire(), precedente,
                            resultat == null ? null : resultat.getId(), resultat == null ? null : resultat.getStatut(),
                            resultat == null ? null : resultat.getMotifRejet()));
                }
                if (resultat != null && resultat.getStatut() == StatutResultat.VALIDE) {
                    precedente = resultat.getValeur();
                }
            }
        }
        lignes.sort(Comparator.comparing(PeriodeASaisirDto::dateEcheance).thenComparing(PeriodeASaisirDto::indicateurCode));
        return lignes;
    }

    private boolean ouvert(Indicateur indicateur, Map<UUID, Boolean> cache) {
        return cache.computeIfAbsent(indicateur.getObjectifId(), objectifId -> objectifs.findById(objectifId)
                .flatMap(o -> exercicesLus.findById(o.getExerciceId()))
                .map(Exercice::getStatut)
                .map(statut -> statut == StatutExercice.OUVERT)
                .orElse(false));
    }

    /**
     * Un appel au moteur de circuit, ses refus traduits : 404, aucun circuit configuré ; 403, le
     * moteur refuse la décision à l'appelant ; injoignable, 503 — et rien n'est enregistré.
     */
    private static <T> T appelerLeCircuit(Supplier<T> appel) {
        try {
            return appel.get();
        } catch (FeignException.NotFound e) {
            throw conflit("Aucun circuit de validation des résultats n'est configuré : voyez avec l'administrateur.");
        } catch (FeignException.Forbidden e) {
            throw new BusinessException("Le circuit de validation refuse cette décision : elle revient au pilote du processus.",
                    HttpStatus.FORBIDDEN);
        } catch (FeignException.Conflict e) {
            throw conflit("Le circuit de validation est dans un autre état : rechargez le résultat.");
        } catch (FeignException e) {
            log.warn("Moteur de circuit injoignable : {}", e.getMessage());
            throw new BusinessException("Le circuit de validation est momentanément indisponible : rien n'a été enregistré.",
                    HttpStatus.SERVICE_UNAVAILABLE);
        }
    }

    // ------------------------------------------------------------------ outils

    private ResultatMesure resultatOuRien(UUID id) {
        UUID directionId = DirectionCourante.exiger();
        return depot.findById(id)
                .filter(r -> directionId.equals(r.getDirectionId()))
                .orElseThrow(() -> new BusinessException("Aucun résultat ne porte cet identifiant : " + id, HttpStatus.NOT_FOUND));
    }

    private PeriodeMesure periodeOuRien(UUID id) {
        UUID directionId = DirectionCourante.exiger();
        return periodes.findById(id)
                .filter(p -> directionId.equals(p.getDirectionId()))
                .orElseThrow(() -> new BusinessException("Aucune période de mesure ne porte cet identifiant : " + id,
                        HttpStatus.NOT_FOUND));
    }

    private PieceJustificative pieceDuResultat(UUID resultatId, UUID pieceId) {
        return piecesLues.findById(pieceId)
                .filter(p -> resultatId.equals(p.getResultatMesureId()))
                .orElseThrow(() -> new BusinessException("Aucune pièce de ce résultat ne porte cet identifiant : " + pieceId,
                        HttpStatus.NOT_FOUND));
    }

    private ApercuDto apercu(Indicateur i, BigDecimal valeur) {
        return new ApercuDto(RegleDeCalcul.ecart(valeur, i.getCible()),
                RegleDeCalcul.tauxAtteinte(valeur, i.getCible(), i.getSens()),
                RegleDeCalcul.statut(valeur, i.getCible(), i.getSeuilCritique(), i.getSens()));
    }

    private ResultatDto versDto(ResultatMesure r) {
        Indicateur indicateur = indicateursLus.findById(r.getIndicateurId()).orElseThrow();
        return versDto(r, indicateur, periodes.findById(r.getPeriodeMesureId()).orElse(null));
    }

    private ResultatDto versDto(ResultatMesure r, Indicateur i, PeriodeMesure p) {
        return new ResultatDto(r.getId(), r.getPeriodeMesureId(), p == null ? null : p.getLibelle(), i.getId(), i.getCode(),
                i.getIntitule(), r.getStructureId(), r.getValeur(), r.getCommentaire(), r.getFacteursContribution(),
                r.getStatut(), r.getSaisiParId(), r.getSaisiParNom(), r.getDateSaisie(), r.getDateSoumission(),
                r.getValideParId(), r.getValideParNom(), r.getDateValidation(), r.getMotifRejet(),
                r.getValeur() == null ? null : apercu(i, r.getValeur()),
                r.getId() == null ? 0 : piecesLues.countByResultatMesureId(r.getId()));
    }

    private Journal.Objet objet(ResultatMesure r) {
        return objet(r, indicateursLus.findById(r.getIndicateurId()).orElse(null));
    }

    private static Journal.Objet objet(ResultatMesure r, Indicateur i) {
        String code = i == null ? null : i.getCode();
        return new Journal.Objet(ENTITE, r.getId(), code, r.getStructureId(), r.getDirectionId());
    }

    private static String texteOuRien(String texte) {
        return texte == null || texte.isBlank() ? null : texte.strip();
    }

    private static String texte(BigDecimal valeur) {
        return valeur == null ? "—" : valeur.stripTrailingZeros().toPlainString();
    }

    private static BusinessException refus(String message) {
        return new BusinessException(message, HttpStatus.BAD_REQUEST);
    }

    private static BusinessException conflit(String message) {
        return new BusinessException(message, HttpStatus.CONFLICT);
    }
}
