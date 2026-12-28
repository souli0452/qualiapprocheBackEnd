package com.qualiapproche.evaluation.service;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.utils.SecurityUtils;
import com.qualiapproche.evaluation.client.Annuaire;
import com.qualiapproche.evaluation.client.Parametrage;
import com.qualiapproche.evaluation.dto.ActionMaitriseRisqueDto;
import com.qualiapproche.evaluation.dto.AuditDto;
import com.qualiapproche.evaluation.dto.FiltreProgramme;
import com.qualiapproche.evaluation.dto.RedactionRapportDto;
import com.qualiapproche.evaluation.dto.RubriqueRapportDto;
import com.qualiapproche.evaluation.entities.ActionMaitriseRisque;
import com.qualiapproche.evaluation.entities.Audit;
import com.qualiapproche.evaluation.entities.Auditeur;
import com.qualiapproche.evaluation.entities.ChecklistAudit;
import com.qualiapproche.evaluation.entities.EvaluationRQAPBF;
import com.qualiapproche.evaluation.entities.NoeudReferentiel;
import com.qualiapproche.evaluation.entities.RubriqueRapport;
import com.qualiapproche.evaluation.entities.Signature;
import com.qualiapproche.evaluation.enumeration.ActionJournal;
import com.qualiapproche.evaluation.enumeration.NiveauEfficacite;
import com.qualiapproche.evaluation.enumeration.OrigineDocument;
import com.qualiapproche.evaluation.enumeration.StatutAudit;
import com.qualiapproche.evaluation.enumeration.StatutChecklist;
import com.qualiapproche.evaluation.enumeration.StatutConstat;
import com.qualiapproche.evaluation.enumeration.StatutEvaluation;
import com.qualiapproche.evaluation.enumeration.StatutRapportGlobal;
import com.qualiapproche.evaluation.enumeration.StatutSignature;
import com.qualiapproche.evaluation.repository.AuditRepository;
import com.qualiapproche.evaluation.repository.ChecklistAuditRepository;
import com.qualiapproche.evaluation.repository.ConstatRepository;
import com.qualiapproche.evaluation.repository.NoeudReferentielRepository;
import com.qualiapproche.evaluation.repository.EvaluationRQAPBFRepository;
import com.qualiapproche.evaluation.repository.SignatureRepository;
import com.qualiapproche.evaluation.repository.TypeAuditRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Le programme d'audit : planifier, composer l'équipe, conduire, clôturer.
 *
 * <p>Les transitions de statut sont celles de l'entité ; ce service vérifie ce qu'elle ne peut
 * pas voir seule — l'équipe disponible et indépendante, les constats en suspens, le circuit de
 * signature — puis lui délègue le changement.</p>
 */
@Service
@RequiredArgsConstructor
public class AuditService {

    private static final String QUOI = "audit";
    private static final Sort ORDRE = Sort.by(Sort.Order.asc("dateDebutPrevue"), Sort.Order.asc("reference"));

    private final AuditRepository depot;
    private final TypeAuditRepository types;
    private final Parametrage parametrage;
    private final ChecklistAuditRepository checklists;
    private final ConstatRepository constats;
    private final SignatureRepository signatures;
    private final NoeudReferentielRepository noeuds;
    private final EvaluationRQAPBFRepository evaluations;
    private final AuditeurService auditeurs;
    private final CodificationDocumentService codification;
    private final FichiersAudit fichiers;
    private final Annuaire annuaire;
    private final org.springframework.context.ApplicationEventPublisher evenements;
    private final TransmissionVersM05 transmission;
    private final JournalDeLAudit journal;
    private final AnnoncesDeLAudit annonces;
    private final MotifDeModification motifs;
    private final VisibiliteDesAudits visibilite;
    private final com.qualiapproche.evaluation.repository.LigneDeModificationRepository demandes;

    @Transactional(readOnly = true)
    public Page<AuditDto> rechercher(FiltreProgramme filtre, Pageable pageable) {
        UUID directionId = Perimetre.exigerUneDirection();
        Pageable range = pageable.getSort().isSorted() ? pageable
                : PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), ORDRE);
        Page<Audit> page = depot.findAll(visibilite.restreindre(SpecificationsAudit.du(directionId, filtre,
                SecurityUtils.getCurrentUserId(), LocalDate.now())), range);
        Map<UUID, Double> scores = scoresDeMaturite(page.getContent().stream().map(Audit::getId).toList());
        return page.map(a -> {
            AuditDto dto = versDto(a);
            dto.setScoreMaturite(scores.get(a.getId()));
            return dto;
        });
    }

    /**
     * Le score de maturité de chaque audit : sa dernière évaluation RQAP-BF validée, à défaut la
     * plus récente. En une requête pour toute la page, et non une par ligne.
     */
    public Map<UUID, Double> scoresDeMaturite(List<UUID> auditIds) {
        if (auditIds.isEmpty()) {
            return Map.of();
        }
        Map<UUID, Double> scores = new java.util.HashMap<>();
        evaluationsRetenues(evaluations.findAllByAuditIdIn(auditIds))
                .forEach((auditId, e) -> scores.put(auditId, e.getScoreGlobal()));
        return scores;
    }

    /**
     * L'évaluation qui parle pour chaque audit : sa dernière validée, à défaut la plus récente
     * notée. Le score affiché et le radar du tableau de bord en dépendent tous deux : s'ils
     * choisissaient chacun la leur, un audit montrerait 54 % devant un radar vide.
     */
    public static Map<UUID, EvaluationRQAPBF> evaluationsRetenues(List<EvaluationRQAPBF> evaluees) {
        Map<UUID, EvaluationRQAPBF> retenues = new java.util.HashMap<>();
        evaluees.stream()
                .filter(e -> e.getScoreGlobal() != null)
                .collect(Collectors.groupingBy(e -> e.getAudit().getId()))
                .forEach((auditId, liste) -> liste.stream()
                        .max(java.util.Comparator
                                .comparing((EvaluationRQAPBF e) -> e.getStatut() == StatutEvaluation.VALIDEE)
                                .thenComparing(EvaluationRQAPBF::getDateEvaluation))
                        .ifPresent(e -> retenues.put(auditId, e)));
        return retenues;
    }

    @Transactional(readOnly = true)
    public AuditDto lire(UUID id) {
        Audit audit = sienOuRien(id);
        AuditDto dto = versDto(audit);
        dto.setScoreMaturite(scoresDeMaturite(List.of(audit.getId())).get(audit.getId()));
        return dto;
    }

    @Transactional
    public AuditDto creer(AuditDto saisie) {
        Perimetre.exigerUneDirection();
        Audit audit = Audit.builder()
                .reference(codification.genererReference(CodificationDocumentService.AUDIT))
                .statut(StatutAudit.PLANIFIE)
                .build();
        recopier(saisie, audit);
        Audit cree = depot.save(audit);
        journal.acte(cree, JournalDeLAudit.AUDIT, ActionJournal.CREATION);
        return avecAvertissements(cree);
    }

    /**
     * L'audit, et ce qui passera mais gênera plus tard : l'absence d'un pilote joignable ne se
     * découvrait qu'au partage du plan (rapport d'observations, point 6). Elle n'empêche rien : un
     * programme se compose souvent avant que les pilotes soient désignés.
     */
    private AuditDto avecAvertissements(Audit audit) {
        AuditDto dto = versDto(audit);
        List<String> avertissements = new ArrayList<>();
        if (audit.getProcessusId() != null && !annonces.unPiloteEstJoignable(audit)) {
            avertissements.add("Aucun pilote avec une adresse connue n'a été trouvé pour le processus"
                    + " audité : le plan d'audit ne pourra pas lui être envoyé tant qu'il n'est pas désigné.");
        }
        // La validation le refusera : autant le savoir en composant l'équipe.
        java.util.stream.Stream.concat(java.util.stream.Stream.ofNullable(audit.getResponsableEquipe()),
                        audit.getMembresEquipe().stream()).distinct().filter(m -> m.aConflitInteret(audit))
                .forEach(m -> avertissements.add(nomPourUnMessage(m) + " appartient au processus audité ou le pilote :"
                        + " l'audit ne pourra pas être validé avec cette équipe."));
        dto.setAvertissements(avertissements.isEmpty() ? null : avertissements);
        return dto;
    }

    @Transactional
    public AuditDto modifier(UUID id, AuditDto saisie) {
        Audit audit = sienOuRien(id);
        audit.exigerModifiable();
        exigerSansDecisionEnAttente(audit);
        Map<String, String> avant = JournalDeLAudit.releve(audit);
        recopier(saisie, audit);
        // Validé, l'audit a passé les contrôles d'équipe : une retouche ne doit pas les contourner
        // en y glissant un auditeur en conflit d'intérêts, ou déjà pris sur les nouvelles dates.
        if (audit.getStatut() != StatutAudit.PLANIFIE) {
            audit.exigerDatesEtResponsable();
            verifierLEquipe(audit);
        }
        Map<String, String> apres = JournalDeLAudit.releve(audit);
        if (audit.getStatut() != StatutAudit.PLANIFIE && !avant.equals(apres)) {
            motifs.exiger(saisie.getMotifModification(), "L'audit " + audit.getReference());
        }
        journal.modifications(audit, JournalDeLAudit.AUDIT, avant, apres, saisie.getMotifModification());
        return avecAvertissements(depot.save(audit));
    }

    /**
     * Refuse de changer ce qu'un approbateur est en train de lire : un programme en approbation, ou
     * un audit qu'une demande de modification propose déjà de changer.
     */
    private void exigerSansDecisionEnAttente(Audit audit) {
        if (audit.getProgramme() != null
                && audit.getProgramme().getStatut() == com.qualiapproche.evaluation.enumeration.StatutProgramme.EN_APPROBATION) {
            throw new BusinessException("Le programme " + audit.getProgramme().getReference() + " attend son approbation :"
                    + " l'audit " + audit.getReference() + " ne change pas d'ici là.", HttpStatus.CONFLICT);
        }
        if (demandes.existsByAuditIdAndDemandeStatut(audit.getId(),
                com.qualiapproche.evaluation.enumeration.StatutDemande.EN_APPROBATION)) {
            throw new BusinessException("Une demande de modification de l'audit " + audit.getReference()
                    + " attend son approbation : il ne change pas d'ici là.", HttpStatus.CONFLICT);
        }
    }

    /** Ne supprime qu'un audit encore planifié : au-delà, il a une histoire, et s'annule. */
    @Transactional
    public void supprimer(UUID id) {
        Audit audit = sienOuRien(id);
        if (audit.getStatut() != StatutAudit.PLANIFIE) {
            throw new BusinessException("L'audit " + audit.getReference() + " est " + audit.getStatut()
                    + " : il s'annule, il ne se supprime plus.", HttpStatus.CONFLICT);
        }
        exigerSansDecisionEnAttente(audit);
        journal.acte(audit, JournalDeLAudit.AUDIT, ActionJournal.SUPPRESSION);
        depot.delete(audit);
    }

    @Transactional
    public AuditDto valider(UUID id) {
        Audit audit = sienOuRien(id);
        exigerSansDecisionEnAttente(audit);
        if (audit.getProgramme() != null && audit.getStatut() == StatutAudit.PLANIFIE) {
            throw new BusinessException("L'audit " + audit.getReference() + " se valide par l'approbation de son programme, "
                    + audit.getProgramme().getReference() + ".", HttpStatus.CONFLICT);
        }
        verifierLEquipe(audit);
        audit.valider();
        journal.acte(audit, JournalDeLAudit.AUDIT, ActionJournal.VALIDATION);
        AuditDto valide = avecAvertissements(depot.save(audit));
        evenements.publishEvent(new AnnoncesDeLAudit.Annonce(audit.getId(), AnnoncesDeLAudit.Geste.VALIDATION));
        return valide;
    }

    /**
     * Valide d'un geste une série d'audits du programme.
     *
     * <p>Tout ou rien : un programme validé à moitié laisserait croire, à la relecture, que les
     * audits restés planifiés ont été écartés. Le premier audit qui ne passe pas arrête le lot,
     * et son message dit lequel et pourquoi.</p>
     */
    @Transactional
    public List<AuditDto> validerProgramme(List<UUID> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        return ids.stream().distinct().map(this::valider).toList();
    }

    @Transactional
    public AuditDto demarrer(UUID id) {
        Audit audit = sienOuRien(id);
        audit.demarrer();
        journal.acte(audit, JournalDeLAudit.AUDIT, ActionJournal.DEMARRAGE);
        return versDto(depot.save(audit));
    }

    @Transactional
    public AuditDto annuler(UUID id) {
        Audit audit = sienOuRien(id);
        exigerSansDecisionEnAttente(audit);
        exigerRapportHorsValidation(audit, "annuler l'audit");
        audit.annuler();
        journal.acte(audit, JournalDeLAudit.AUDIT, ActionJournal.ANNULATION);
        return versDto(depot.save(audit));
    }

    /**
     * Clôt l'audit, ou dit ce qui l'en empêche.
     *
     * <p>Trois conditions, vérifiées dans l'ordre où on les lève en pratique :</p>
     * <ol>
     *   <li>aucun constat ne reste en brouillon ou en compilation : tout ce qui a été relevé a été
     *       tranché par l'équipe ;</li>
     *   <li>le rapport existe — rédigé ici, ou chargé quand le type d'audit le fait signer
     *       ailleurs ;</li>
     *   <li>sauf circuit externe, le circuit de signature est posé et entièrement signé.</li>
     * </ol>
     */
    @Transactional
    public AuditDto cloturer(UUID id) {
        Audit audit = sienOuRien(id);
        List<String> raisons = raisonsDeNePasCloturer(audit);
        if (!raisons.isEmpty()) {
            throw new BusinessException(raisons.get(0), HttpStatus.CONFLICT);
        }
        audit.cloturer();
        journal.acte(audit, JournalDeLAudit.AUDIT, ActionJournal.CLOTURE);
        return versDto(depot.save(audit));
    }

    /**
     * Ce qui empêche encore la clôture, dans l'ordre où on le lève en pratique ; vide si rien.
     *
     * <p>La même liste sert au refus de clôturer et à l'écran de réalisation, qui grise « Terminer
     * l'audit » en disant pourquoi : les deux ne peuvent pas diverger.</p>
     */
    public List<String> raisonsDeNePasCloturer(Audit audit) {
        List<String> raisons = new ArrayList<>();
        if (audit.getStatut() != StatutAudit.EN_COURS) {
            raisons.add("L'audit " + audit.getReference() + " est " + audit.getStatut()
                    + " : seul un audit en cours se clôture.");
        }
        long enSuspens = constats.countByAuditIdAndStatutIn(audit.getId(),
                EnumSet.of(StatutConstat.BROUILLON, StatutConstat.COMPILE));
        if (enSuspens > 0) {
            raisons.add(enSuspens + " constat(s) de l'audit " + audit.getReference()
                    + " restent en brouillon ou en compilation : l'équipe doit les publier ou les"
                    + " écarter avant la clôture.");
        }
        // Un écart sans dossier NC sortirait de tout suivi une fois l'audit clos.
        EcartsPublies sansDossier = transmission.enAttente(audit.getId());
        int ecartsEnAttente = sansDossier.constatIds().size() + sansDossier.notationIds().size();
        if (ecartsEnAttente > 0) {
            raisons.add(ecartsEnAttente + " écart(s) de l'audit " + audit.getReference() + " attendent encore"
                    + " leur transmission au module Non-conformités : reprenez la transmission avant la clôture.");
        }
        boolean circuitExterne = audit.getType() != null && audit.getType().isCircuitExterne();
        if (circuitExterne) {
            if (audit.getFichierRapport() == null) {
                raisons.add("Ce type d'audit fait signer son rapport hors de l'application : chargez le"
                        + " rapport signé avant de clôturer.");
            }
        } else if (audit.getRapportGlobal() != null) {
            if (audit.getRapportGlobal().getStatut() != StatutRapportGlobal.DIFFUSE) {
                raisons.add("Le rapport " + audit.getRapportGlobal().getReference() + ", qui couvre " + audit.getReference()
                        + ", n'est pas encore approuvé.");
            }
        } else {
            List<Signature> circuit = signatures.findAllByAuditIdOrderByOrdreAsc(audit.getId());
            if (circuit.isEmpty()) {
                raisons.add("Aucun circuit de signature n'est posé sur le rapport de " + audit.getReference() + ".");
            } else if (circuit.stream().filter(Signature::estActif).anyMatch(s -> s.getStatut() != StatutSignature.SIGNEE)) {
                raisons.add("Le rapport de " + audit.getReference() + " n'est pas encore signé par tout le circuit.");
            }
        }
        return raisons;
    }

    /** Les conclusions et recommandations, tant que le rapport n'est pas parti en signature. */
    @Transactional
    public AuditDto rediger(UUID id, RedactionRapportDto redaction) {
        Audit audit = sienOuRien(id);
        if (audit.getStatut() != StatutAudit.EN_COURS) {
            throw new BusinessException("Le rapport se rédige pendant l'audit ; " + audit.getReference()
                    + " est " + audit.getStatut() + ".", HttpStatus.CONFLICT);
        }
        exigerRapportSansVisa(audit, "reprendre ses conclusions");
        Map<String, String> avant = JournalDeLAudit.releveDuRapport(audit);
        audit.setConclusionsRapport(redaction.getConclusions());
        audit.setRecommandationsRapport(redaction.getRecommandations());
        // Un écran qui ignore encore les rubriques ne les envoie pas : il ne doit pas les effacer.
        if (redaction.getRubriques() != null) {
            audit.getRubriquesRapport().clear();
            redaction.getRubriques().forEach(r ->
                    audit.getRubriquesRapport().add(new RubriqueRapport(r.getTitre().strip(), r.getContenu())));
        }
        journal.modifications(audit, JournalDeLAudit.RAPPORT, avant, JournalDeLAudit.releveDuRapport(audit), null);
        return versDto(depot.save(audit));
    }

    @Transactional
    public AuditDto chargerRapport(UUID id, MultipartFile fichier) {
        Audit audit = sienOuRien(id);
        if (audit.getStatut().estTermine()) {
            throw new BusinessException("L'audit " + audit.getReference() + " est " + audit.getStatut()
                    + " : son rapport ne se remplace plus.", HttpStatus.CONFLICT);
        }
        exigerRapportHorsValidation(audit, "remplacer le rapport");
        audit.setFichierRapport(fichiers.deposer(fichier, audit.getId().toString(), "rapport"));
        String ancien = audit.getNomFichierRapport();
        audit.setNomFichierRapport(FichiersAudit.nomDOrigine(fichier));
        journal.fichier(audit, JournalDeLAudit.RAPPORT, ancien, audit.getNomFichierRapport());
        if (audit.getReferenceRapport() == null) {
            audit.setReferenceRapport(codification.genererReference(CodificationDocumentService.RAPPORT_AUDIT));
        }
        audit.setOrigineRapport(OrigineDocument.CHARGE);
        return versDto(depot.save(audit));
    }

    @Transactional(readOnly = true)
    public InputStream contenuDuRapport(UUID id) {
        return fichiers.contenu(exigerRapportLisible(id).getFichierRapport());
    }

    /** Le nom sous lequel rendre le rapport chargé, extension comprise. */
    @Transactional(readOnly = true)
    public String nomDuRapport(UUID id) {
        Audit audit = exigerRapportLisible(id);
        return audit.getNomFichierRapport() != null ? audit.getNomFichierRapport() : "rapport-audit";
    }

    @Transactional
    public AuditDto evaluerEfficacite(UUID auditId, UUID actionId, NiveauEfficacite niveau) {
        Audit audit = sienOuRien(auditId);
        ActionMaitriseRisque action = audit.getActionsMaitriseRisques().stream()
                .filter(a -> a.getId().equals(actionId)).findFirst()
                .orElseThrow(() -> new BusinessException("Aucune action de maîtrise du risque ne porte"
                        + " cet identifiant dans l'audit " + audit.getReference() + ".", HttpStatus.NOT_FOUND));
        action.evaluerEfficacite(niveau);
        return versDto(depot.save(audit));
    }

    /**
     * Refuse un geste qui changerait le rapport après qu'un signataire l'a visé.
     *
     * <p>Le rapport se compose à la lecture, à partir des constats publiés et de la dernière
     * évaluation RQAP-BF validée : sans ce verrou, ce qui a été signé et ce qui s'archive
     * pourraient différer. Reposer le circuit efface les visas et rouvre le rapport.</p>
     */
    public void exigerRapportSansVisa(Audit audit, String geste) {
        exigerRapportHorsValidation(audit, geste);
        if (audit.getRapportGlobal() != null) {
            return;
        }
        if (signatures.existsByAuditIdAndStatut(audit.getId(), StatutSignature.SIGNEE)) {
            throw new BusinessException("Le rapport de " + audit.getReference() + " a déjà reçu un visa :"
                    + " " + geste + " changerait ce qui a été signé. Reposez le circuit de signature"
                    + " pour le reprendre.", HttpStatus.CONFLICT);
        }
    }

    private static void exigerRapportHorsValidation(Audit audit, String geste) {
        if (estVerrouille(audit)) {
            throw new BusinessException("Le rapport " + audit.getRapportGlobal().getReference() + " est "
                    + (audit.getRapportGlobal().getStatut() == StatutRapportGlobal.DIFFUSE ? "diffusé" : "en validation")
                    + " : " + geste + " changerait ce qui a été soumis.", HttpStatus.CONFLICT);
        }
    }

    private static boolean estVerrouille(Audit audit) {
        return audit.getRapportGlobal() != null && !audit.getRapportGlobal().getStatut().estModifiable();
    }

    /** L'audit, s'il est de la direction de l'appelant et de ceux qu'il peut voir. */
    @Transactional(readOnly = true)
    public Audit sienOuRien(UUID id) {
        Audit audit = Perimetre.sienneOuRien(depot, id, QUOI);
        exigerVisible(audit);
        return audit;
    }

    /**
     * Refuse l'audit que l'appelant ne peut pas voir. Un constat, une évaluation ou une preuve se
     * lisent aussi par leur propre identifiant : ils passent par ici, sans quoi le filtre se
     * contournerait.
     */
    public void exigerVisible(Audit audit) {
        if (visibilite.estRestreinte() && !visibilite.voit(audit)) {
            throw new BusinessException("Aucun(e) " + QUOI + " ne porte cet identifiant : " + audit.getId(), HttpStatus.NOT_FOUND);
        }
    }

    /** L'audit, si l'appelant peut en lire le rapport : l'audité attend sa diffusion. */
    @Transactional(readOnly = true)
    public Audit exigerRapportLisible(UUID id) {
        Audit audit = sienOuRien(id);
        if (visibilite.estRestreinte() && !visibilite.voitLeRapport(audit)) {
            throw new BusinessException("Le rapport de " + audit.getReference() + " vous sera ouvert à sa diffusion,"
                    + " une fois approuvé.", HttpStatus.FORBIDDEN);
        }
        return audit;
    }

    /**
     * L'équipe peut-elle conduire cet audit ?
     *
     * <p>Chacun de ses membres doit être actif, indépendant du processus audité, et libre sur la
     * période. Vérifié à la validation, et non à chaque saisie : un programme se compose par
     * retouches, et refuser chaque brouillon incomplet le rendrait impossible à écrire.</p>
     */
    public void verifierLEquipe(Audit audit) {
        Set<Auditeur> equipe = new LinkedHashSet<>(audit.getMembresEquipe());
        if (audit.getResponsableEquipe() != null) {
            equipe.add(audit.getResponsableEquipe());
        }
        for (Auditeur auditeur : equipe) {
            if (auditeur.aConflitInteret(audit)) {
                throw new BusinessException(nomPourUnMessage(auditeur) + " appartient au"
                        + " processus audité ou le pilote : il ne peut pas l'auditer.", HttpStatus.CONFLICT);
            }
            if (!auditeurs.estDisponible(auditeur, audit.getDateDebutPrevue(), audit.getDateFinPrevue(),
                    audit.getId())) {
                throw new BusinessException(nomPourUnMessage(auditeur) + " est inactif ou"
                        + " déjà engagé sur un autre audit pendant cette période.", HttpStatus.CONFLICT);
            }
        }
    }

    private static boolean estDeLEquipe(Audit audit, String utilisateurId) {
        if (utilisateurId == null) {
            return false;
        }
        if (audit.getResponsableEquipe() != null
                && utilisateurId.equals(audit.getResponsableEquipe().getUtilisateurId())) {
            return true;
        }
        return audit.getMembresEquipe().stream().anyMatch(m -> utilisateurId.equals(m.getUtilisateurId()));
    }

    /**
     * « L'auditeur Awa Traoré », pour un message lu à l'écran.
     *
     * <p>Le message citait l'identifiant Keycloak de l'auditeur, une suite de chiffres que personne
     * ne sait relier à un collègue. Si l'annuaire ne répond pas, le message reste juste sans le nom
     * plutôt que d'exposer l'identifiant.</p>
     */
    private String nomPourUnMessage(Auditeur auditeur) {
        String nom = annuaire.personne(auditeur.getUtilisateurId());
        if (nom == null || nom.isBlank() || nom.equals(auditeur.getUtilisateurId())) {
            return "Un auditeur de l'équipe";
        }
        return "L'auditeur " + nom;
    }

    private void recopier(AuditDto saisie, Audit cible) {
        if (saisie.getDateDebutPrevue() != null && saisie.getDateFinPrevue() != null
                && saisie.getDateFinPrevue().isBefore(saisie.getDateDebutPrevue())) {
            throw new BusinessException("La date de fin précède la date de début.", HttpStatus.BAD_REQUEST);
        }
        // Une durée qui ne tient pas dans la période passait : 3 jours pour un audit du 22 au 23.
        Integer periode = dureeEntre(saisie.getDateDebutPrevue(), saisie.getDateFinPrevue());
        if (saisie.getDureeEstimeeJours() != null && periode != null && saisie.getDureeEstimeeJours() > periode) {
            throw new BusinessException("La durée estimée (" + saisie.getDureeEstimeeJours() + " jours) dépasse la"
                    + " période de l'audit (" + periode + " jour" + (periode > 1 ? "s" : "") + ").", HttpStatus.BAD_REQUEST);
        }
        if (saisie.getDureeEstimeeJours() != null && saisie.getDureeEstimeeJours() < 1) {
            throw new BusinessException("La durée estimée se compte en jours : au moins un.", HttpStatus.BAD_REQUEST);
        }
        cible.setObjectifsAudit(saisie.getObjectifsAudit());
        cible.setPorteeAudit(saisie.getPorteeAudit());
        cible.setCriteresAudit(saisie.getCriteresAudit());
        cible.setDateDebutPrevue(saisie.getDateDebutPrevue());
        cible.setDateFinPrevue(saisie.getDateFinPrevue());
        cible.setDureeEstimeeJours(saisie.getDureeEstimeeJours() != null ? saisie.getDureeEstimeeJours()
                : dureeEntre(saisie.getDateDebutPrevue(), saisie.getDateFinPrevue()));
        cible.setNiveauRisque(saisie.getNiveauRisque());
        cible.setOrganismeExterne(saisie.getOrganismeExterne());
        cible.setReferentiels(saisie.getReferentiels() == null ? new ArrayList<>()
                : new ArrayList<>(saisie.getReferentiels().stream().filter(r -> r != null && !r.isBlank())
                        .map(String::strip).distinct().toList()));
        cible.setDescriptionRisque(saisie.getDescriptionRisque());
        cible.setProcessusId(saisie.getProcessusId());
        cible.setType(Perimetre.sienneOuNul(types, saisie.getTypeAuditId(), "type d'audit"));
        cible.setResponsableEquipe(saisie.getResponsableEquipeId() == null ? null
                : auditeurs.sienOuRien(saisie.getResponsableEquipeId()));

        // Seuls les sites ajoutés se vérifient : un site retiré du paramétrage depuis reste sur
        // l'audit qui le citait, et ne doit pas en bloquer la retouche.
        List<UUID> siteIds = ids(saisie.getSiteIds());
        parametrage.exigerDesSitesActifs(siteIds.stream().filter(s -> !cible.getSiteIds().contains(s)).toList());
        cible.getSiteIds().clear();
        cible.getSiteIds().addAll(siteIds);
        cible.getMembresEquipe().clear();
        ids(saisie.getMembreEquipeIds()).forEach(m -> cible.getMembresEquipe().add(auditeurs.sienOuRien(m)));
        cible.getChecklists().clear();
        for (UUID c : ids(saisie.getChecklistIds())) {
            ChecklistAudit checklist = Perimetre.sienneOuRien(checklists, c, "checklist");
            if (checklist.getStatut() != StatutChecklist.PUBLIEE) {
                throw new BusinessException("La checklist « " + checklist.getNom() + " » n'est pas publiée :"
                        + " elle ne peut pas encore servir à un audit.", HttpStatus.CONFLICT);
            }
            cible.getChecklists().add(checklist);
        }
        cible.getDomainesRqapbf().clear();
        for (UUID d : ids(saisie.getDomaineRqapbfIds())) {
            NoeudReferentiel domaine = Perimetre.sienneOuRien(noeuds, d, "domaine RQAP-BF");
            if (domaine.getParent() != null) {
                throw new BusinessException("« " + domaine.getCode() + " » n'est pas un domaine du référentiel"
                        + " RQAP-BF, mais l'une de ses subdivisions.", HttpStatus.BAD_REQUEST);
            }
            cible.getDomainesRqapbf().add(domaine);
        }
        recopierLesActions(saisie.getActionsMaitriseRisques(), cible);
    }

    /**
     * Les actions de maîtrise du risque, par identifiant : une action reprise garde son
     * évaluation d'efficacité, une nouvelle part non évaluée, une absente est retirée.
     */
    private void recopierLesActions(List<ActionMaitriseRisqueDto> saisies, Audit cible) {
        Map<UUID, ActionMaitriseRisque> existantes = cible.getActionsMaitriseRisques().stream()
                .collect(Collectors.toMap(ActionMaitriseRisque::getId, a -> a));
        List<ActionMaitriseRisque> retenues = new ArrayList<>();
        for (ActionMaitriseRisqueDto saisie : saisies == null ? List.<ActionMaitriseRisqueDto>of() : saisies) {
            ActionMaitriseRisque action = saisie.getId() == null ? null : existantes.get(saisie.getId());
            if (action == null) {
                action = ActionMaitriseRisque.builder().audit(cible).efficacite(NiveauEfficacite.NON_EVALUEE).build();
            }
            action.setLibelle(saisie.getLibelle());
            action.setResponsable(saisie.getResponsable());
            action.setDelai(saisie.getDelai());
            retenues.add(action);
        }
        cible.getActionsMaitriseRisques().clear();
        cible.getActionsMaitriseRisques().addAll(retenues);
    }

    private static List<UUID> ids(List<UUID> ids) {
        return ids == null ? List.of() : ids.stream().filter(java.util.Objects::nonNull).distinct().toList();
    }

    private static Integer dureeEntre(LocalDate debut, LocalDate fin) {
        return debut == null || fin == null ? null : (int) ChronoUnit.DAYS.between(debut, fin) + 1;
    }

    AuditDto versDto(Audit audit) {
        boolean rapportMasque = visibilite.estRestreinte() && !visibilite.voitLeRapport(audit);
        return AuditDto.builder()
                .id(audit.getId())
                .reference(audit.getReference())
                .objectifsAudit(audit.getObjectifsAudit())
                .porteeAudit(audit.getPorteeAudit())
                .criteresAudit(audit.getCriteresAudit())
                .dateDebutPrevue(audit.getDateDebutPrevue())
                .dateFinPrevue(audit.getDateFinPrevue())
                .dureeEstimeeJours(audit.getDureeEstimeeJours())
                .dateDebutReelle(audit.getDateDebutReelle())
                .niveauRisque(audit.getNiveauRisque())
                .descriptionRisque(audit.getDescriptionRisque())
                .statut(audit.getStatut())
                .enRetard(audit.estEnRetard(LocalDate.now()))
                .joursDeRetard(audit.joursDeRetard(LocalDate.now()))
                .origineRapport(audit.getOrigineRapport())
                .rapportCharge(audit.getFichierRapport() != null)
                .nomFichierRapport(audit.getNomFichierRapport())
                .referenceRapport(audit.getReferenceRapport())
                .rapportEnSignature(audit.getRapportGlobal() != null ? estVerrouille(audit) : audit.getId() != null
                        && signatures.existsByAuditIdAndStatut(audit.getId(), StatutSignature.SIGNEE))
                .programmeId(audit.getProgramme() == null ? null : audit.getProgramme().getId())
                .rapportGlobalId(audit.getRapportGlobal() == null ? null : audit.getRapportGlobal().getId())
                .conclusionsRapport(rapportMasque ? null : audit.getConclusionsRapport())
                .recommandationsRapport(rapportMasque ? null : audit.getRecommandationsRapport())
                .rubriquesRapport(rapportMasque ? List.of() : audit.getRubriquesRapport().stream()
                        .map(r -> new RubriqueRapportDto(r.getTitre(), r.getContenu())).toList())
                .organismeExterne(audit.getOrganismeExterne())
                .referentiels(List.copyOf(audit.getReferentiels()))
                .domaineRqapbfIds(audit.getDomainesRqapbf().stream().map(NoeudReferentiel::getId).toList())
                .typeAuditId(audit.getType() == null ? null : audit.getType().getId())
                .typeAuditLibelle(audit.getType() == null ? null : audit.getType().getLibelle())
                .circuitExterne(audit.getType() != null && audit.getType().isCircuitExterne())
                .processusId(audit.getProcessusId())
                .siteIds(List.copyOf(audit.getSiteIds()))
                .responsableEquipeId(audit.getResponsableEquipe() == null ? null : audit.getResponsableEquipe().getId())
                .membreEquipeIds(audit.getMembresEquipe().stream().map(Auditeur::getId).toList())
                .jeSuisDeLEquipe(estDeLEquipe(audit, SecurityUtils.getCurrentUserId()))
                .checklistIds(audit.getChecklists().stream().map(ChecklistAudit::getId).toList())
                .actionsMaitriseRisques(audit.getActionsMaitriseRisques().stream()
                        .map(a -> ActionMaitriseRisqueDto.builder()
                                .id(a.getId())
                                .libelle(a.getLibelle())
                                .responsable(a.getResponsable())
                                .delai(a.getDelai())
                                .efficacite(a.getEfficacite())
                                .build())
                        .toList())
                .build();
    }
}
