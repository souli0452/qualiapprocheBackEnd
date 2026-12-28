package com.qualiapproche.evaluation.service;

import com.qualiapproche.common.config.PermissionChecker;
import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.utils.SecurityUtils;
import com.qualiapproche.evaluation.dto.DemandeDeModificationDto;
import com.qualiapproche.evaluation.dto.LigneDeModificationDto;
import com.qualiapproche.evaluation.entities.Audit;
import com.qualiapproche.evaluation.entities.Auditeur;
import com.qualiapproche.evaluation.entities.DemandeDeModification;
import com.qualiapproche.evaluation.entities.LigneDeModification;
import com.qualiapproche.evaluation.entities.ProgrammeAudit;
import com.qualiapproche.evaluation.enumeration.ActionJournal;
import com.qualiapproche.evaluation.enumeration.NatureDeModification;
import com.qualiapproche.evaluation.enumeration.StatutAudit;
import com.qualiapproche.evaluation.enumeration.StatutDemande;
import com.qualiapproche.evaluation.enumeration.StatutProgramme;
import com.qualiapproche.evaluation.repository.AuditRepository;
import com.qualiapproche.evaluation.repository.AuditeurRepository;
import com.qualiapproche.evaluation.repository.DemandeDeModificationRepository;
import com.qualiapproche.evaluation.repository.LigneDeModificationRepository;
import com.qualiapproche.evaluation.repository.ProgrammeAuditRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Changer un programme déjà approuvé : la demande, sa revalidation, puis son application.
 *
 * <p>Jusqu'à l'approbation, le programme approuvé reste en vigueur : la demande ne garde que ses
 * propositions, et les audits ne bougent pas. Approuvée, elle s'applique et le programme change de
 * version ; refusée, elle reste au dossier et rien n'a changé.</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DemandeDeModificationService {

    private static final DateTimeFormatter JOUR = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final DemandeDeModificationRepository depot;
    private final LigneDeModificationRepository lignes;
    private final ProgrammeAuditService programmes;
    private final ProgrammeAuditRepository depotDesProgrammes;
    private final AuditRepository depotDesAudits;
    private final AuditService audits;
    private final AuditeurService auditeurs;
    private final AuditeurRepository vivier;
    private final CircuitsDeLAudit circuits;
    private final JournalDeLAudit journal;
    private final VisibiliteDesAudits visibilite;
    private final ApplicationEventPublisher evenements;
    private final PermissionChecker permissions;

    @Transactional(readOnly = true)
    public List<DemandeDeModificationDto> duProgramme(UUID programmeId) {
        return depot.findAllByProgrammeIdOrderByCreatedAtDesc(programmes.sienOuRien(programmeId).getId()).stream()
                .map(this::versDto).toList();
    }

    @Transactional(readOnly = true)
    public DemandeDeModificationDto lire(UUID id) {
        return versDto(Perimetre.sienneOuRien(depot, id, "demande de modification"));
    }

    /** Dépose la demande et l'envoie à l'approbation. */
    @Transactional
    public DemandeDeModificationDto demander(UUID programmeId, DemandeDeModificationDto saisie) {
        ProgrammeAudit programme = programmes.sienOuRien(programmeId);
        if (programme.getStatut() != StatutProgramme.APPROUVE) {
            throw new BusinessException("Le programme " + programme.getReference() + " n'est pas encore approuvé :"
                    + " il se modifie directement.", HttpStatus.CONFLICT);
        }
        if (saisie.getMotif() == null || saisie.getMotif().isBlank()) {
            throw new BusinessException("Dites pourquoi le programme doit changer.", HttpStatus.BAD_REQUEST);
        }
        if (saisie.getLignes() == null || saisie.getLignes().isEmpty()) {
            throw new BusinessException("Une demande porte au moins un changement.", HttpStatus.BAD_REQUEST);
        }
        if (saisie.getLignes().stream().map(LigneDeModificationDto::getAuditId).distinct().count() < saisie.getLignes().size()) {
            throw new BusinessException("Un même audit figure deux fois dans la demande.", HttpStatus.BAD_REQUEST);
        }
        DemandeDeModification demande = DemandeDeModification.builder().programme(programme)
                .motif(saisie.getMotif().strip()).build();
        for (LigneDeModificationDto l : saisie.getLignes()) {
            LigneDeModification ligne = ligne(demande, l);
            exigerAutorise(ligne);
            controler(programme, ligne);
            demande.getLignes().add(ligne);
        }
        DemandeDeModification deposee = depot.save(demande);
        circuits.soumettre(deposee.getId(), CircuitsDeLAudit.MODIFICATION, programme.getReference(), programme.getDirectionId(),
                CourrielsDAudit.description("intitule", programme.getIntitule(), "motif", demande.getMotif(),
                        "changements", demande.getLignes().stream().map(DemandeDeModificationService::enClair)
                                .collect(Collectors.joining(" ; ")),
                        "createur", SecurityUtils.getAuteurNom()));
        demande.getLignes().forEach(l -> journal.acte(l.getAudit(), JournalDeLAudit.MODIFICATION, ActionJournal.SOUMISSION,
                demande.getMotif()));
        return versDto(deposee);
    }

    /**
     * Qui planifie les audits demande tout changement ; le responsable d'une équipe, seulement celui
     * de l'audit qu'il mène (rapport d'observations, point 3).
     */
    private void exigerAutorise(LigneDeModification ligne) {
        if (permissions.detient("audit-write")) {
            return;
        }
        Auditeur responsable = ligne.getAudit().getResponsableEquipe();
        String moi = SecurityUtils.getCurrentUserId();
        if (ligne.getNature() != NatureDeModification.MODIFICATION || responsable == null || moi == null
                || !moi.equals(responsable.getUtilisateurId())) {
            throw new BusinessException("Seuls le responsable qualité et, pour modifier l'audit qu'il mène, le responsable de"
                    + " l'équipe demandent un changement : audit " + ligne.getAudit().getReference() + ".", HttpStatus.FORBIDDEN);
        }
    }

    private LigneDeModification ligne(DemandeDeModification demande, LigneDeModificationDto l) {
        Audit audit = audits.sienOuRien(l.getAuditId());
        if (lignes.existsByAuditIdAndDemandeStatut(audit.getId(), StatutDemande.EN_APPROBATION)) {
            throw new BusinessException("Une demande de modification attend déjà son approbation pour l'audit "
                    + audit.getReference() + ".", HttpStatus.CONFLICT);
        }
        LigneDeModification ligne = LigneDeModification.builder().demande(demande).audit(audit).nature(l.getNature()).build();
        if (l.getNature() == NatureDeModification.MODIFICATION) {
            ligne.setDateDebutPrevue(l.getDateDebutPrevue());
            ligne.setDateFinPrevue(l.getDateFinPrevue());
            ligne.setProcessusId(l.getProcessusId());
            ligne.setResponsableEquipeId(l.getResponsableEquipeId() == null ? null
                    : auditeurs.sienOuRien(l.getResponsableEquipeId()).getId());
            if (l.getMembreEquipeIds() != null) {
                ligne.setMembresModifies(true);
                ligne.setMembreEquipeIds(l.getMembreEquipeIds().stream().filter(Objects::nonNull).distinct()
                        .map(m -> auditeurs.sienOuRien(m).getId().toString()).toList());
            }
        }
        return ligne;
    }

    /** Le changement est-il possible aujourd'hui ? Vérifié à la demande, puis de nouveau à l'approbation. */
    private void controler(ProgrammeAudit programme, LigneDeModification ligne) {
        Audit audit = ligne.getAudit();
        if (ligne.getNature() == NatureDeModification.AJOUT) {
            if (audit.getProgramme() != null || audit.getStatut() != StatutAudit.PLANIFIE) {
                throw new BusinessException("L'audit " + audit.getReference() + " ne peut pas être ajouté : seul un audit"
                        + " planifié et encore hors de tout programme le peut.", HttpStatus.CONFLICT);
            }
            ProgrammeAuditService.exigerDansLAnnee(programme, audit.getReference(), audit.getDateDebutPrevue());
            audit.exigerDatesEtResponsable();
            audits.verifierLEquipe(audit);
            return;
        }
        if (audit.getProgramme() == null || !audit.getProgramme().getId().equals(programme.getId())) {
            throw new BusinessException("L'audit " + audit.getReference() + " ne figure pas au programme "
                    + programme.getReference() + ".", HttpStatus.CONFLICT);
        }
        audit.exigerModifiable();
        if (ligne.getNature() == NatureDeModification.MODIFICATION) {
            Audit vise = projeter(ligne);
            if (vise.getDateDebutPrevue() != null && vise.getDateFinPrevue() != null
                    && vise.getDateFinPrevue().isBefore(vise.getDateDebutPrevue())) {
                throw new BusinessException("Audit " + audit.getReference() + " : la date de fin précède la date de début.",
                        HttpStatus.BAD_REQUEST);
            }
            if (JournalDeLAudit.releve(audit).equals(releveApres(audit, vise))) {
                throw new BusinessException("La demande ne change rien à l'audit " + audit.getReference() + ".",
                        HttpStatus.BAD_REQUEST);
            }
            ProgrammeAuditService.exigerDansLAnnee(programme, audit.getReference(), vise.getDateDebutPrevue());
            vise.exigerDatesEtResponsable();
            audits.verifierLEquipe(vise);
        }
    }

    /** L'audit tel qu'il serait : une copie, pour contrôler sans toucher à celui en vigueur. */
    private Audit projeter(LigneDeModification l) {
        Audit a = l.getAudit();
        Audit vise = Audit.builder().reference(a.getReference()).statut(a.getStatut())
                .dateDebutPrevue(l.getDateDebutPrevue() != null ? l.getDateDebutPrevue() : a.getDateDebutPrevue())
                .dateFinPrevue(l.getDateFinPrevue() != null ? l.getDateFinPrevue() : a.getDateFinPrevue())
                .processusId(l.getProcessusId() != null ? l.getProcessusId() : a.getProcessusId())
                .responsableEquipe(l.getResponsableEquipeId() != null ? auditeur(l.getResponsableEquipeId()) : a.getResponsableEquipe())
                .membresEquipe(new LinkedHashSet<>(!l.isMembresModifies() ? a.getMembresEquipe()
                        : l.getMembreEquipeIds().stream().map(UUID::fromString).map(this::auditeur).toList()))
                .build();
        vise.setId(a.getId());
        return vise;
    }

    private static Map<String, String> releveApres(Audit audit, Audit vise) {
        Map<String, String> releve = JournalDeLAudit.releve(audit);
        Map<String, String> propose = JournalDeLAudit.releve(vise);
        JournalDeLAudit.CHAMPS_D_UNE_DEMANDE.forEach(champ -> releve.put(champ, propose.get(champ)));
        return releve;
    }

    private Auditeur auditeur(UUID id) {
        return vivier.findById(id).orElseThrow(() -> new BusinessException("Un auditeur proposé a quitté le vivier.",
                HttpStatus.CONFLICT));
    }

    /**
     * La décision du circuit. Approuvée, la demande s'applique ligne par ligne.
     *
     * <p>Une ligne devenue impossible — l'audit a démarré, l'auditeur a été pris ailleurs depuis — ne
     * bloque pas les autres et ne fait pas échouer l'approbation : elle dit pourquoi elle n'a pas
     * été appliquée.</p>
     */
    @Transactional
    public void surDecision(UUID id, DecisionDuCircuit decision) {
        DemandeDeModification demande = depot.findById(id).orElse(null);
        if (demande == null || demande.getStatut() != StatutDemande.EN_APPROBATION || !decision.termine()) {
            log.info("Décision du circuit sur la demande de modification {} sans effet : {}.", id,
                    demande == null ? "introuvable" : demande.getStatut());
            return;
        }
        demande.decider(decision.approuve(), decision.auteurNom(), decision.commentaire());
        if (!decision.approuve()) {
            demande.getLignes().forEach(l -> journal.acte(l.getAudit(), JournalDeLAudit.MODIFICATION, ActionJournal.RENVOI,
                    decision.commentaire()));
            depot.save(demande);
            return;
        }
        ProgrammeAudit programme = demande.getProgramme();
        boolean change = false;
        for (LigneDeModification ligne : demande.getLignes()) {
            try {
                controler(programme, ligne);
                appliquer(programme, ligne, demande.getMotif());
                change = true;
            } catch (BusinessException e) {
                ligne.setNonAppliquee(e.getMessage());
                journal.acte(ligne.getAudit(), JournalDeLAudit.MODIFICATION, ActionJournal.RENVOI,
                        "Approuvée mais non appliquée : " + e.getMessage());
                log.warn("Demande {} : changement de l'audit {} non appliqué : {}", id, ligne.getAudit().getReference(), e.getMessage());
            }
        }
        if (change) {
            programme.setVersion(programme.getVersion() + 1);
            programme.setApprouvePar(decision.auteurNom());
            programme.setApprouveLe(demande.getDecideeLe());
            depotDesProgrammes.save(programme);
        }
        depot.save(demande);
    }

    private void appliquer(ProgrammeAudit programme, LigneDeModification ligne, String motif) {
        Audit audit = ligne.getAudit();
        journal.acte(audit, JournalDeLAudit.MODIFICATION, ActionJournal.APPROBATION, motif);
        switch (ligne.getNature()) {
            case AJOUT -> {
                audit.setProgramme(programme);
                audit.valider();
                evenements.publishEvent(new AnnoncesDeLAudit.Annonce(audit.getId(), AnnoncesDeLAudit.Geste.VALIDATION));
            }
            case ANNULATION -> {
                Set<String> equipe = equipe(audit);
                audit.annuler();
                journal.acte(audit, JournalDeLAudit.AUDIT, ActionJournal.ANNULATION, motif);
                evenements.publishEvent(new AnnoncesDuProgramme.AuditModifie(audit.getId(), equipe, Set.of(),
                        audit.getProcessusId(), "L'audit est annulé", motif));
            }
            default -> {
                Map<String, String> avant = JournalDeLAudit.releve(audit);
                Set<String> ancienneEquipe = equipe(audit);
                UUID ancienProcessus = audit.getProcessusId();
                Audit vise = projeter(ligne);
                boolean datesChangees = !Objects.equals(audit.getDateDebutPrevue(), vise.getDateDebutPrevue())
                        || !Objects.equals(audit.getDateFinPrevue(), vise.getDateFinPrevue());
                audit.setDateDebutPrevue(vise.getDateDebutPrevue());
                audit.setDateFinPrevue(vise.getDateFinPrevue());
                if (datesChangees) {
                    // La durée suivait les anciennes dates : la garder afficherait 3 jours pour un audit de 2.
                    audit.setDureeEstimeeJours((int) java.time.temporal.ChronoUnit.DAYS
                            .between(audit.getDateDebutPrevue(), audit.getDateFinPrevue()) + 1);
                }
                audit.setProcessusId(vise.getProcessusId());
                audit.setResponsableEquipe(vise.getResponsableEquipe());
                audit.getMembresEquipe().clear();
                audit.getMembresEquipe().addAll(vise.getMembresEquipe());
                audit.setStatut(audit.getStatut() == StatutAudit.EN_RETARD
                        && !audit.getDateDebutPrevue().isBefore(LocalDate.now()) ? StatutAudit.EN_PREPARATION : audit.getStatut());
                journal.modifications(audit, JournalDeLAudit.AUDIT, avant, JournalDeLAudit.releve(audit), motif);
                evenements.publishEvent(new AnnoncesDuProgramme.AuditModifie(audit.getId(), ancienneEquipe, equipe(audit),
                        ancienProcessus, enClair(ligne), motif));
            }
        }
        depotDesAudits.save(audit);
    }

    private static Set<String> equipe(Audit audit) {
        return Stream.concat(Stream.ofNullable(audit.getResponsableEquipe()), audit.getMembresEquipe().stream())
                .map(Auditeur::getUtilisateurId).filter(Objects::nonNull).collect(Collectors.toCollection(LinkedHashSet::new));
    }

    /** « AUD-2026-004 : dates du 12/02/2027 au 13/02/2027, équipe modifiée ». */
    static String enClair(LigneDeModification l) {
        String reference = l.getAudit().getReference();
        if (l.getNature() == NatureDeModification.AJOUT) {
            return reference + " : ajouté au programme";
        }
        if (l.getNature() == NatureDeModification.ANNULATION) {
            return reference + " : annulé";
        }
        List<String> quoi = new ArrayList<>();
        if (l.getDateDebutPrevue() != null || l.getDateFinPrevue() != null) {
            LocalDate debut = l.getDateDebutPrevue() != null ? l.getDateDebutPrevue() : l.getAudit().getDateDebutPrevue();
            LocalDate fin = l.getDateFinPrevue() != null ? l.getDateFinPrevue() : l.getAudit().getDateFinPrevue();
            quoi.add("dates du " + (debut == null ? "—" : debut.format(JOUR)) + " au " + (fin == null ? "—" : fin.format(JOUR)));
        }
        if (l.getProcessusId() != null) {
            quoi.add("processus audité modifié");
        }
        if (l.getResponsableEquipeId() != null) {
            quoi.add("responsable d'équipe remplacé");
        }
        if (l.isMembresModifies()) {
            quoi.add("auditeurs associés modifiés");
        }
        return reference + " : " + String.join(", ", quoi);
    }

    private DemandeDeModificationDto versDto(DemandeDeModification d) {
        return DemandeDeModificationDto.builder().id(d.getId()).programmeId(d.getProgramme().getId()).motif(d.getMotif())
                .statut(d.getStatut()).observation(d.getObservation()).demandeePar(d.getCurrentUserfullName())
                .demandeeLe(d.getCreatedAt()).decideePar(d.getDecideePar()).decideeLe(d.getDecideeLe())
                .lignes(d.getLignes().stream().filter(l -> visibilite.voit(l.getAudit())).map(l -> LigneDeModificationDto.builder()
                        .auditId(l.getAudit().getId()).auditReference(l.getAudit().getReference()).nature(l.getNature())
                        .dateDebutPrevue(l.getDateDebutPrevue()).dateFinPrevue(l.getDateFinPrevue())
                        .processusId(l.getProcessusId()).responsableEquipeId(l.getResponsableEquipeId())
                        .membreEquipeIds(!l.isMembresModifies() ? null : l.getMembreEquipeIds() == null ? List.of()
                                : l.getMembreEquipeIds().stream().map(UUID::fromString).toList())
                        .nonAppliquee(l.getNonAppliquee()).build()).toList())
                .build();
    }
}
