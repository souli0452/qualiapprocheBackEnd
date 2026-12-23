package com.qualiapproche.planification.service;

import com.qualiapproche.common.dto.WorkflowSummaryDto;
import com.qualiapproche.common.dto.WorkflowValidationRequestDto;
import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.parametrage.DirectionCourante;
import com.qualiapproche.common.utils.SecurityUtils;
import com.qualiapproche.planification.client.CircuitClient;
import com.qualiapproche.planification.dto.ApercuDto;
import com.qualiapproche.planification.dto.DecisionSaisie;
import com.qualiapproche.planification.dto.JournalDto;
import com.qualiapproche.planification.dto.PeriodeASaisirDto;
import com.qualiapproche.planification.dto.PieceDto;
import com.qualiapproche.planification.dto.RectificationSaisie;
import com.qualiapproche.planification.dto.ResultatDetailDto;
import com.qualiapproche.planification.dto.ResultatDto;
import com.qualiapproche.planification.dto.ResultatSaisie;
import com.qualiapproche.planification.entities.Exercice;
import com.qualiapproche.planification.entities.Indicateur;
import com.qualiapproche.planification.entities.Objectif;
import com.qualiapproche.planification.entities.PeriodeMesure;
import com.qualiapproche.planification.entities.PieceJustificative;
import com.qualiapproche.planification.entities.ResultatMesure;
import com.qualiapproche.planification.entities.UniteMesure;
import com.qualiapproche.planification.enumeration.ActionJournal;
import com.qualiapproche.planification.enumeration.OrigineDonnee;
import com.qualiapproche.planification.enumeration.StatutExercice;
import com.qualiapproche.planification.enumeration.StatutResultat;
import com.qualiapproche.planification.repository.ExerciceRepository;
import com.qualiapproche.planification.repository.IndicateurRepository;
import com.qualiapproche.planification.repository.JournalPilotageRepository;
import com.qualiapproche.planification.repository.ObjectifRepository;
import com.qualiapproche.planification.repository.PeriodeMesureRepository;
import com.qualiapproche.planification.repository.PieceJustificativeRepository;
import com.qualiapproche.planification.repository.ResultatMesureRepository;
import com.qualiapproche.planification.repository.UniteMesureRepository;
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
 * responsable de la mesure de l'indicateur. Valider et rejeter : le pilote seul. Le module en
 * décide, par les habilitations ; le circuit, ouvert avec le pilote pour titulaire — nommé, ou en
 * transition porteur unique du rôle PILOTE —, vérifie seulement que celui qui décide est bien
 * celui-là.</p>
 *
 * <p><b>Le pilote qui saisit lui-même</b> valide d'un geste, sans circuit : « Enregistrer et
 * valider », le résultat portant la trace « auto-validé ». Le responsable qualité saisit comme le
 * copilote : il soumet, le pilote décide.</p>
 *
 * <p><b>Une valeur validée ne se modifie pas</b> : on en demande la rectification, nouvelle version
 * du résultat de la même période, qui suit le même circuit. Tant qu'elle n'est pas acceptée,
 * l'ancienne valeur compte (EN_RECTIFICATION) ; acceptée, l'ancienne passe à RECTIFIE, conservée
 * hors des calculs ; refusée, la demande reste au dossier et l'ancienne redevient VALIDE. Demandée
 * par le pilote lui-même, c'est le responsable qualité qui en décide.</p>
 *
 * <p><b>La double validation</b>, quand l'indicateur la demande : validé par le pilote, le résultat
 * attend la confirmation de l'autorité de validation choisie sur l'indicateur (A_CONFIRMER) et ne
 * compte pas encore ; confirmé, il est VALIDE ; renvoyé, il revient au pilote, dans un nouveau
 * circuit. La seconde validation est tenue ici : le circuit garde la décision du pilote.</p>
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
    private final Habilitations habilitations;
    private final TitulaireDesResultats titulaires;
    private final Cloche cloche;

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
        Saisi saisi = enregistrer(periodeId, saisie);
        return versDto(saisi.resultat(), saisi.indicateur(), saisi.periode());
    }

    /**
     * Le pilote saisit et valide d'un geste, sans circuit (note « Circuit de validation en cas de
     * modification », question 2). La preuve reste exigée : jointe au brouillon, s'il le faut,
     * avant ce geste. Le résultat porte la trace « auto-validé par » son pilote.
     */
    @Transactional
    public ResultatDto enregistrerEtValider(UUID periodeId, ResultatSaisie saisie) {
        PeriodeMesure periode = periodeOuRien(periodeId);
        Indicateur indicateur = indicateurs.deLaDirection(periode.getIndicateurId());
        processus.exigerPilote(indicateur.getStructureId());
        Saisi saisi = enregistrer(periodeId, saisie);
        ResultatMesure resultat = saisi.resultat();
        exigerPreuve(indicateur, resultat.getId());
        resultat.setDateSoumission(LocalDateTime.now());
        resultat.setAutoValide(true);
        noterLaValidation(resultat, SecurityUtils.getAuteurId(), SecurityUtils.getAuteurNom());
        if (indicateur.isDoubleValidation()) {
            attendreLaConfirmation(resultat, indicateur, ActionJournal.AUTO_VALIDATION, StatutResultat.BROUILLON);
        } else {
            finaliser(resultat, ActionJournal.AUTO_VALIDATION, StatutResultat.BROUILLON);
        }
        return versDto(resultat, indicateur, periode);
    }

    private record Saisi(ResultatMesure resultat, Indicateur indicateur, PeriodeMesure periode) {
    }

    private Saisi enregistrer(UUID periodeId, ResultatSaisie saisie) {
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

        ResultatMesure resultat = courant(periodeId).orElse(null);
        BigDecimal ancienne = null;
        if (resultat == null) {
            resultat = new ResultatMesure();
            resultat.setPeriodeMesureId(periodeId);
            resultat.setIndicateurId(indicateur.getId());
            resultat.setStructureId(indicateur.getStructureId());
            resultat.setNumeroVersion(1);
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
        return new Saisi(enregistre, indicateur, periode);
    }

    // ------------------------------------------------------------------ rectification

    /**
     * Demande la rectification d'un résultat validé, ou reprend la demande pas encore soumise : une
     * nouvelle version en brouillon, à laquelle joindre la nouvelle preuve, puis à soumettre. La
     * version validée n'est pas touchée et compte toujours.
     */
    @Transactional
    public ResultatDto demanderRectification(UUID id, RectificationSaisie saisie) {
        ResultatMesure validee = resultatOuRien(id);
        Indicateur indicateur = indicateurs.deLaDirection(validee.getIndicateurId());
        exigerDemandeur(indicateur);
        if (validee.getStatut() == StatutResultat.EN_RECTIFICATION) {
            throw conflit("Une demande de rectification de ce résultat est déjà soumise : attendez la décision.");
        }
        if (validee.getStatut() != StatutResultat.VALIDE) {
            throw conflit("Seul un résultat validé se rectifie ; avant la validation, il se corrige.");
        }
        exigerExerciceOuvert(indicateur);
        String motif = saisie == null ? null : texteOuRien(saisie.motif());
        if (motif == null) {
            throw refus("Le motif de la rectification est obligatoire.");
        }
        if (saisie.valeur() == null) {
            throw refus("La nouvelle valeur est obligatoire.");
        }
        verifierBornes(indicateur, saisie.valeur());

        List<ResultatMesure> versions = depot.findAllByPeriodeMesureIdOrderByNumeroVersionAsc(validee.getPeriodeMesureId());
        ResultatMesure demande = versions.stream()
                .filter(r -> id.equals(r.getRectifieId()) && r.getStatut() == StatutResultat.BROUILLON)
                .findFirst().orElse(null);
        BigDecimal ancienne = null;
        if (demande == null) {
            demande = new ResultatMesure();
            demande.setPeriodeMesureId(validee.getPeriodeMesureId());
            demande.setIndicateurId(validee.getIndicateurId());
            demande.setStructureId(validee.getStructureId());
            demande.setRectifieId(id);
            demande.setNumeroVersion(Math.max(1, versions.stream().mapToInt(ResultatMesure::getNumeroVersion).max().orElse(1)) + 1);
        } else {
            ancienne = demande.getValeur();
        }
        demande.setValeur(saisie.valeur());
        demande.setMotifRectification(motif);
        demande.setCommentaire(texteOuRien(saisie.commentaire()));
        demande.setFacteursContribution(texteOuRien(saisie.facteursContribution()));
        demande.setStatut(StatutResultat.BROUILLON);
        demande.setSaisiParId(SecurityUtils.getAuteurId());
        demande.setSaisiParNom(SecurityUtils.getAuteurNom());
        demande.setDateSaisie(LocalDateTime.now());
        ResultatMesure enregistree = depot.save(demande);
        if (ancienne == null) {
            journal.action(objet(enregistree, indicateur), ActionJournal.CREATION, "motif", null, motif);
        } else if (ancienne.compareTo(saisie.valeur()) != 0) {
            journal.action(objet(enregistree, indicateur), ActionJournal.MODIFICATION, "valeur", texte(ancienne), texte(saisie.valeur()));
        }
        return versDto(enregistree, indicateur, periodeOuRien(validee.getPeriodeMesureId()));
    }

    // ------------------------------------------------------------------ soumission (UC-13)

    /** Soumet le résultat au pilote : contrôle la preuve, puis ouvre le circuit dans la structure du processus. */
    @Transactional
    public ResultatDto soumettre(UUID id) {
        ResultatMesure resultat = resultatOuRien(id);
        Indicateur indicateur = indicateurs.deLaDirection(resultat.getIndicateurId());
        PeriodeMesure periode = periodeOuRien(resultat.getPeriodeMesureId());
        if (resultat.estUneRectification()) {
            exigerDemandeur(indicateur);
        } else {
            exigerSaisie(indicateur);
        }
        exigerModifiable(resultat);
        exigerExerciceOuvert(indicateur);
        exigerPreuve(indicateur, id);

        // Le pilote ne décide pas de la rectification qu'il demande : le responsable qualité en décide,
        // et se désigne titulaire au moment de décider. Compte le rôle du demandeur, et non celui de qui
        // soumet : demandée par le pilote puis soumise par son copilote, la rectification serait sinon
        // allée au pilote, qui aurait validé sa propre demande.
        boolean decisionQualite = resultat.estUneRectification()
                && lireLAnnuaire(() -> habilitations.estPilote(indicateur.getStructureId(), resultat.getSaisiParId()));
        String titulaire = decisionQualite ? null : lireLAnnuaire(() -> habilitations.titulaireDesDecisions(indicateur.getStructureId()));
        WorkflowSummaryDto circuitOuvrable = appelerLeCircuit(() -> circuit.circuitAOuvrir(FAMILLE));
        appelerLeCircuit(() -> circuit.ouvrir(id, FAMILLE, circuitOuvrable.getId(),
                reference(resultat, indicateur, periode), indicateur.getStructureId().toString(), titulaire));

        if (resultat.estUneRectification()) {
            ResultatMesure remplacee = versionRemplacee(resultat);
            remplacee.setStatut(StatutResultat.EN_RECTIFICATION);
            depot.save(remplacee);
        }
        resultat.setDecisionQualite(decisionQualite);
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
        appelerLeCircuit(() -> decider(resultat,
                () -> circuit.valider(id, WorkflowValidationRequestDto.builder().comments(commentaire).build())));
        accepter(resultat, SecurityUtils.getAuteurId(), SecurityUtils.getAuteurNom());
        return versDto(resultat);
    }

    @Transactional
    public ResultatDto rejeter(UUID id, DecisionSaisie decision) {
        String motif = decision == null ? null : texteOuRien(decision.commentaire());
        if (motif == null) {
            throw refus("Le motif du rejet est obligatoire.");
        }
        ResultatMesure resultat = aDecider(id);
        appelerLeCircuit(() -> decider(resultat,
                () -> circuit.rejeter(id, WorkflowValidationRequestDto.builder().comments(motif).build())));
        refuser(resultat, motif);
        return versDto(resultat);
    }

    // ------------------------------------------------------------------ double validation

    /** L'autorité de validation confirme la validation du pilote : le résultat compte. */
    @Transactional
    public ResultatDto confirmer(UUID id, DecisionSaisie decision) {
        ResultatMesure resultat = aConfirmer(id);
        resultat.setConfirmeParId(SecurityUtils.getAuteurId());
        resultat.setConfirmeParNom(SecurityUtils.getAuteurNom());
        resultat.setDateConfirmation(LocalDateTime.now());
        String commentaire = decision == null ? null : texteOuRien(decision.commentaire());
        if (commentaire != null) {
            resultat.setCommentaire(resultat.getCommentaire() == null ? commentaire : resultat.getCommentaire() + "\n" + commentaire);
        }
        finaliser(resultat, ActionJournal.CONFIRMATION, StatutResultat.A_CONFIRMER);
        return versDto(resultat);
    }

    /**
     * L'autorité de validation renvoie le résultat au pilote, avec son motif : la validation du pilote
     * est défaite, un nouveau circuit s'ouvre chez lui. Il valide de nouveau, ou rejette vers l'auteur.
     */
    @Transactional
    public ResultatDto renvoyerAuPilote(UUID id, DecisionSaisie decision) {
        String motif = decision == null ? null : texteOuRien(decision.commentaire());
        if (motif == null) {
            throw refus("Le motif du renvoi est obligatoire.");
        }
        ResultatMesure resultat = aConfirmer(id);
        Indicateur indicateur = indicateurs.deLaDirection(resultat.getIndicateurId());
        PeriodeMesure periode = periodeOuRien(resultat.getPeriodeMesureId());
        String titulaire = resultat.isDecisionQualite() ? null
                : lireLAnnuaire(() -> habilitations.titulaireDesDecisions(indicateur.getStructureId()));
        WorkflowSummaryDto circuitOuvrable = appelerLeCircuit(() -> circuit.circuitAOuvrir(FAMILLE));
        appelerLeCircuit(() -> circuit.ouvrir(id, FAMILLE, circuitOuvrable.getId(),
                reference(resultat, indicateur, periode) + " · renvoyé par l'autorité", indicateur.getStructureId().toString(), titulaire));

        String piloteQuiAvaitValide = resultat.getValideParId();
        resultat.setStatut(StatutResultat.SOUMIS);
        resultat.setMotifRejet(motif);
        resultat.setValideParId(null);
        resultat.setValideParNom(null);
        resultat.setDateValidation(null);
        resultat.setAutoValide(false);
        resultat.setDateSoumission(LocalDateTime.now());
        ResultatMesure renvoye = depot.save(resultat);
        journal.action(objet(renvoye, indicateur), ActionJournal.RENVOI, "motif", null, motif);
        if (piloteQuiAvaitValide != null) {
            cloche.sonner(piloteQuiAvaitValide, "PILOTAGE_RESULTAT_RENVOYE:" + id + ":" + renvoye.getDateSoumission(),
                    "PILOTAGE_RESULTAT_RENVOYE", "Résultat renvoyé : " + reference(resultat, indicateur, periode),
                    "L'autorité de validation ne l'a pas confirmé : " + motif, indicateur.getStructureId(), id.toString(),
                    "RESULTAT_MESURE");
        }
        return versDto(renvoye, indicateur, periode);
    }

    /**
     * Une décision prise depuis l'écran du circuit, reçue par le courtier. Sans effet si le
     * résultat n'attend plus de décision : elle a déjà été appliquée par l'espace de pilotage.
     *
     * <p>Son auteur est revérifié, comme le fait {@link #aDecider} pour une décision prise ici : le
     * circuit ne connaît que le titulaire qu'on lui a désigné, et la permission de décider partout
     * y passe outre. Une décision d'un autre que celui qu'attend le module est ignorée, avec un
     * avertissement, plutôt que refusée : rendre le message au courtier ne la rendrait pas plus
     * recevable.</p>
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
        boolean approuve = "APPROVED".equalsIgnoreCase(issue);
        if (!approuve && !"REJECTED".equalsIgnoreCase(issue)) {
            return;
        }
        if (!auteurAttendu(resultat, auteurId)) {
            log.warn("Décision {} du circuit sur le résultat {} ignorée : son auteur {} n'est pas {}.", issue, id, auteurId,
                    resultat.isDecisionQualite() ? "le responsable qualité attendu (il est le demandeur de la rectification)"
                            : "le pilote du processus " + resultat.getStructureId());
            return;
        }
        if (approuve) {
            accepter(resultat, auteurId, auteurNom);
        } else {
            refuser(resultat, commentaire != null && !commentaire.isBlank() ? commentaire.strip() : "Rejeté depuis le circuit");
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
                historique.findAllByEntiteIdOrderByCreatedAtAsc(id).stream().map(JournalDto::de).toList(),
                depot.findAllByPeriodeMesureIdOrderByNumeroVersionAsc(resultat.getPeriodeMesureId()).stream()
                        .map(this::versDto).toList());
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
                .filter(ResultatMesure::estCourant)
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
        if (!processus.estPiloteOuCopilote(processusId) && !processus.porteeGlobale()) {
            String moi = SecurityUtils.getAuteurId();
            suivis = suivis.stream().filter(i -> Objects.equals(moi, i.getResponsableMesureId())).toList();
        }
        return periodesASaisir(suivis);
    }

    /** Les résultats qui attendent la confirmation de l'appelant, autorité de validation de leur indicateur. */
    @Transactional(readOnly = true)
    public List<ResultatDto> mesConfirmations() {
        String moi = SecurityUtils.getCurrentUserId();
        if (moi == null) {
            return List.of();
        }
        Map<UUID, Indicateur> parId = indicateursLus.findAllByDirectionIdAndAutoriteValidationIdOrderByCodeAsc(
                        DirectionCourante.exiger(), moi).stream()
                .filter(Indicateur::isDoubleValidation)
                .collect(Collectors.toMap(Indicateur::getId, Function.identity()));
        if (parId.isEmpty()) {
            return List.of();
        }
        return depot.findAllByIndicateurIdInAndStatutIn(parId.keySet(), List.of(StatutResultat.A_CONFIRMER)).stream()
                .sorted(Comparator.comparing(ResultatMesure::getDateValidation, Comparator.nullsLast(Comparator.naturalOrder())))
                .map(this::versDto)
                .toList();
    }

    /** Les périodes à saisir de tous les indicateurs dont l'appelant est responsable de la mesure. */
    @Transactional(readOnly = true)
    public List<PeriodeASaisirDto> mesSaisies() {
        return periodesASaisir(indicateursLus.findAllByDirectionIdAndResponsableMesureIdAndActifTrueOrderByCodeAsc(
                DirectionCourante.exiger(), SecurityUtils.getAuteurId()));
    }

    // ------------------------------------------------------------------ règles

    /**
     * Saisir : pilote ou copilote du processus, responsable de la mesure de l'indicateur, ou
     * responsable qualité — qui soumet alors au pilote, n'étant pas propriétaire du processus.
     */
    boolean peutSaisir(Indicateur indicateur) {
        return peutDemanderRectification(indicateur) || processus.porteeGlobale();
    }

    /** Demander une rectification : le pilote, le copilote ou le responsable de la mesure. */
    boolean peutDemanderRectification(Indicateur indicateur) {
        return processus.estPiloteOuCopilote(indicateur.getStructureId())
                || Objects.equals(SecurityUtils.getAuteurId(), indicateur.getResponsableMesureId());
    }

    private void exigerSaisie(Indicateur indicateur) {
        if (!peutSaisir(indicateur)) {
            throw new BusinessException("La saisie de cet indicateur est réservée au pilote, au copilote du processus,"
                    + " au responsable de la mesure et au responsable qualité.", HttpStatus.FORBIDDEN);
        }
    }

    private void exigerDemandeur(Indicateur indicateur) {
        if (!peutDemanderRectification(indicateur)) {
            throw new BusinessException("La rectification d'un résultat se demande par le pilote, le copilote du processus"
                    + " ou le responsable de la mesure.", HttpStatus.FORBIDDEN);
        }
    }

    /** La preuve est exigée à toute validation, auto-validation comprise. */
    private void exigerPreuve(Indicateur indicateur, UUID resultatId) {
        if (indicateur.isPreuveObligatoire() && piecesLues.countByResultatMesureId(resultatId) == 0) {
            throw refus("Une pièce justificative est obligatoire pour cet indicateur.");
        }
    }

    /** Le résultat qui attend la confirmation de l'appelant, autorité de validation de son indicateur. */
    private ResultatMesure aConfirmer(UUID id) {
        ResultatMesure resultat = resultatOuRien(id);
        Indicateur indicateur = indicateurs.deLaDirection(resultat.getIndicateurId());
        if (!estAutorite(indicateur)) {
            throw new BusinessException("La confirmation revient à l'autorité de validation choisie sur l'indicateur.",
                    HttpStatus.FORBIDDEN);
        }
        if (resultat.getStatut() != StatutResultat.A_CONFIRMER) {
            throw conflit("Seul un résultat validé par le pilote et en attente de confirmation se confirme ou se renvoie.");
        }
        if (Objects.equals(SecurityUtils.getCurrentUserId(), resultat.getValideParId())) {
            throw new BusinessException("Vous avez validé ce résultat comme pilote : sa confirmation revient à une autre personne.",
                    HttpStatus.FORBIDDEN);
        }
        return resultat;
    }

    /** Ce que le circuit et la cloche citent : « IND-GSI-01 · Oct. 2026 », et la version d'une rectification. */
    private static String reference(ResultatMesure resultat, Indicateur indicateur, PeriodeMesure periode) {
        return (indicateur == null ? "" : indicateur.getCode()) + (periode == null ? "" : " · " + periode.getLibelle())
                + (resultat.estUneRectification() ? " · rectification v" + resultat.getNumeroVersion() : "");
    }

    /** La version courante d'une période, s'il y en a une. */
    private Optional<ResultatMesure> courant(UUID periodeId) {
        return depot.findAllByPeriodeMesureIdOrderByNumeroVersionAsc(periodeId).stream()
                .filter(ResultatMesure::estCourant).findFirst();
    }

    private ResultatMesure versionRemplacee(ResultatMesure demande) {
        return depot.findById(demande.getRectifieId())
                .orElseThrow(() -> conflit("La version que cette demande rectifie est introuvable."));
    }

    /** L'appelant est-il l'autorité qui confirme les résultats de cet indicateur ? */
    private static boolean estAutorite(Indicateur indicateur) {
        String moi = SecurityUtils.getCurrentUserId();
        return moi != null && indicateur.isDoubleValidation() && moi.equals(indicateur.getAutoriteValidationId());
    }

    /** Lire : qui peut ouvrir le processus, le responsable de la mesure, ou l'autorité de validation de l'indicateur. */
    private void exigerLecture(Indicateur indicateur) {
        if (!Objects.equals(SecurityUtils.getAuteurId(), indicateur.getResponsableMesureId()) && !estAutorite(indicateur)) {
            processus.exigerAcces(indicateur.getStructureId());
        }
    }

    private static void exigerModifiable(ResultatMesure resultat) {
        if (!MODIFIABLES.contains(resultat.getStatut())) {
            throw conflit(switch (resultat.getStatut()) {
                case SOUMIS -> "Le résultat est soumis : il ne se modifie plus avant la décision.";
                case VALIDE, EN_RECTIFICATION -> "Le résultat est validé : il ne se modifie plus ; demandez sa rectification.";
                default -> "Cette version du résultat n'est plus en cours : elle ne se modifie plus.";
            });
        }
    }

    private void exigerExerciceOuvert(Indicateur indicateur) {
        Objectif objectif = objectifs.findById(indicateur.getObjectifId())
                .orElseThrow(() -> conflit("L'objectif de l'indicateur " + indicateur.getCode() + " est introuvable."));
        exercices.ouvert(objectif.getExerciceId());
    }

    /**
     * Le résultat soumis sur lequel l'appelant décide : le pilote du processus ; pour la rectification
     * que le pilote a demandée, le responsable qualité, qui se désigne alors titulaire du dossier.
     */
    private ResultatMesure aDecider(UUID id) {
        ResultatMesure resultat = resultatOuRien(id);
        if (resultat.isDecisionQualite()) {
            String moi = SecurityUtils.getCurrentUserId();
            if (!processus.porteeGlobale() || Objects.equals(moi, resultat.getSaisiParId())) {
                throw new BusinessException("Cette rectification a été demandée par le pilote : elle revient au responsable qualité.",
                        HttpStatus.FORBIDDEN);
            }
        } else {
            processus.exigerPilote(resultat.getStructureId());
        }
        if (resultat.getStatut() != StatutResultat.SOUMIS) {
            throw conflit("Seul un résultat soumis se valide ou se rejette.");
        }
        if (resultat.isDecisionQualite()) {
            titulaires.designer(id, SecurityUtils.getCurrentUserId());
        }
        return resultat;
    }

    /**
     * L'auteur d'une décision reçue du circuit est-il celui qu'attend le module ? Le titulaire des
     * décisions du processus — son pilote nommé ou, en transition, le porteur unique du rôle PILOTE
     * ({@link Habilitations#titulaireConnu}) ; pour la rectification que le pilote a demandée, le
     * responsable qualité — et jamais le demandeur.
     *
     * <p>Le responsable qualité se reconnaît à sa permission, que seul son jeton porte : un rappel
     * n'en a pas. Le circuit n'admet que le titulaire qu'il s'est désigné en décidant depuis
     * l'espace de pilotage ({@link #aDecider}, qui vérifie la permission) ; le module tient ici ce
     * qu'il sait seul, que le demandeur ne juge pas sa demande. L'annuaire injoignable (processus
     * en transition) laisse remonter son erreur : le message revient au courtier, qui le
     * relivrera.</p>
     */
    private boolean auteurAttendu(ResultatMesure resultat, String auteurId) {
        if (auteurId == null || auteurId.isBlank()) {
            return false;
        }
        if (resultat.isDecisionQualite()) {
            return !auteurId.equals(resultat.getSaisiParId());
        }
        return habilitations.titulaireConnu(resultat.getStructureId()).map(auteurId::equals).orElse(false);
    }

    /** Le titulaire attendu, l'annuaire injoignable valant « inconnu » : le refus du circuit est alors dit tel quel. */
    private Optional<String> titulaireConnu(UUID processusId) {
        try {
            return habilitations.titulaireConnu(processusId);
        } catch (FeignException e) {
            log.warn("Annuaire injoignable, titulaire du processus {} inconnu : {}", processusId, e.getMessage());
            return Optional.empty();
        }
    }

    /** Une question à l'annuaire pendant une requête : injoignable, 503, et rien n'est enregistré. */
    private static <T> T lireLAnnuaire(Supplier<T> lecture) {
        try {
            return lecture.get();
        } catch (FeignException e) {
            log.warn("Annuaire injoignable : {}", e.getMessage());
            throw new BusinessException("L'annuaire des utilisateurs est momentanément indisponible : rien n'a été enregistré.",
                    HttpStatus.SERVICE_UNAVAILABLE);
        }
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

    /**
     * La décision favorable du pilote : une première saisie est validée, une demande de rectification
     * remplace l'ancienne version ; à double validation, l'une et l'autre attendent d'abord l'autorité.
     */
    private void accepter(ResultatMesure resultat, String auteurId, String auteurNom) {
        noterLaValidation(resultat, auteurId, auteurNom);
        // Le pilote qui valide le résultat qu'il a lui-même saisi s'auto-valide, circuit ou non : la
        // trace est la même que par « Enregistrer et valider ».
        resultat.setAutoValide(auteurId != null && auteurId.equals(resultat.getSaisiParId()));
        Indicateur indicateur = indicateursLus.findById(resultat.getIndicateurId()).orElse(null);
        if (indicateur != null && indicateur.isDoubleValidation()) {
            attendreLaConfirmation(resultat, indicateur, ActionJournal.VALIDATION, StatutResultat.SOUMIS);
        } else {
            finaliser(resultat, ActionJournal.VALIDATION, StatutResultat.SOUMIS);
        }
    }

    private static void noterLaValidation(ResultatMesure resultat, String auteurId, String auteurNom) {
        resultat.setValideParId(auteurId);
        resultat.setValideParNom(auteurNom);
        resultat.setDateValidation(LocalDateTime.now());
    }

    /** Validé par le pilote, le résultat attend l'autorité de validation, qu'on prévient ; il ne compte pas encore. */
    private void attendreLaConfirmation(ResultatMesure resultat, Indicateur indicateur, ActionJournal action, StatutResultat avant) {
        resultat.setStatut(StatutResultat.A_CONFIRMER);
        resultat.setMotifRejet(null);
        ResultatMesure aConfirmer = depot.save(resultat);
        journal.action(objet(aConfirmer, indicateur), action, "statut", avant, StatutResultat.A_CONFIRMER);
        String autorite = indicateur.getAutoriteValidationId();
        if (autorite == null) {
            // L'indicateur porte toujours son autorité à double validation (contrainte de la base) : garde-fou.
            log.warn("Résultat {} à confirmer : l'indicateur {} n'a pas d'autorité de validation.",
                    resultat.getId(), indicateur.getCode());
            return;
        }
        PeriodeMesure periode = periodes.findById(resultat.getPeriodeMesureId()).orElse(null);
        cloche.sonner(autorite, "PILOTAGE_RESULTAT_A_CONFIRMER:" + resultat.getId() + ":"
                        + resultat.getDateValidation(), "PILOTAGE_RESULTAT_A_CONFIRMER",
                "Résultat à confirmer : " + reference(resultat, indicateur, periode),
                "Validé par " + resultat.getValideParNom() + " ; il attend votre confirmation pour être pris en compte.",
                resultat.getStructureId(), resultat.getId().toString(), "RESULTAT_MESURE");
    }

    /** Le résultat compte : une demande de rectification remplace l'ancienne version ; le calcul est relancé. */
    private void finaliser(ResultatMesure resultat, ActionJournal action, StatutResultat avant) {
        if (resultat.estUneRectification()) {
            ResultatMesure remplacee = versionRemplacee(resultat);
            remplacee.setStatut(StatutResultat.RECTIFIE);
            // Écrite d'abord : la demande, validée, devient la version courante de la période.
            depot.saveAndFlush(remplacee);
            journal.action(objet(remplacee), ActionJournal.RECTIFICATION, "valeur", texte(remplacee.getValeur()),
                    texte(resultat.getValeur()));
        }
        resultat.setStatut(StatutResultat.VALIDE);
        resultat.setMotifRejet(null);
        ResultatMesure valide = depot.save(resultat);
        journal.action(objet(valide), action, "statut", avant, StatutResultat.VALIDE);
        // Seul un résultat validé compte : le tableau de bord du processus est recalculé, ses alertes
        // réévaluées (UC-14, étape 3 ; UC-23).
        moteur.recalculerIndicateur(valide.getIndicateurId());
    }

    /** La décision défavorable : une première saisie revient à son auteur ; une demande refusée laisse l'ancienne valeur validée. */
    private void refuser(ResultatMesure resultat, String motif) {
        resultat.setMotifRejet(motif);
        if (resultat.estUneRectification()) {
            resultat.setStatut(StatutResultat.RECTIFICATION_REFUSEE);
            depot.save(resultat);
            ResultatMesure remplacee = versionRemplacee(resultat);
            remplacee.setStatut(StatutResultat.VALIDE);
            depot.save(remplacee);
        } else {
            resultat.setStatut(StatutResultat.REJETE);
            depot.save(resultat);
        }
        journal.action(objet(resultat), ActionJournal.REJET, "motif", null, motif);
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
                    .filter(ResultatMesure::estCourant)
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
                if (resultat != null && StatutResultat.COMPTES.contains(resultat.getStatut())) {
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
     * Transmet la décision au circuit. Refusée alors que l'appelant est le titulaire attendu (pilote
     * nommé, ou porteur unique du rôle en transition), c'est que le dossier n'a pas suivi un
     * changement de pilote (circuit injoignable à ce moment-là), ou qu'il a été ouvert sans titulaire
     * avant que le circuit ne l'exige : le titulaire est reporté, puis la décision transmise une
     * seconde fois.
     */
    private Void decider(ResultatMesure resultat, Runnable decision) {
        try {
            decision.run();
            return null;
        } catch (FeignException.Forbidden refus) {
            String moi = SecurityUtils.getCurrentUserId();
            boolean titulaireAttendu = moi != null && titulaireConnu(resultat.getStructureId()).map(moi::equals).orElse(false);
            if (!titulaireAttendu || !titulaires.designer(resultat.getId(), moi)) {
                throw refus;
            }
        }
        decision.run();
        return null;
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
                r.getId() == null ? 0 : piecesLues.countByResultatMesureId(r.getId()),
                r.getNumeroVersion(), r.getRectifieId(), r.getMotifRectification(), r.isAutoValide(), r.isDecisionQualite(),
                r.getConfirmeParNom(), r.getDateConfirmation());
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
