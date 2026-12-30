package com.qualiapproche.evaluation.service;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.spec.Filtres;
import com.qualiapproche.common.utils.SecurityUtils;
import com.qualiapproche.evaluation.dto.AuditResumeDto;
import com.qualiapproche.evaluation.dto.ProgrammeAuditDto;
import com.qualiapproche.evaluation.entities.Audit;
import com.qualiapproche.evaluation.entities.ProgrammeAudit;
import com.qualiapproche.evaluation.enumeration.ActionJournal;
import com.qualiapproche.evaluation.enumeration.StatutAudit;
import com.qualiapproche.evaluation.enumeration.StatutProgramme;
import com.qualiapproche.evaluation.repository.AuditRepository;
import com.qualiapproche.evaluation.repository.ProgrammeAuditRepository;
import com.qualiapproche.evaluation.repository.ProgrammeAuditSpecification;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Le programme annuel d'audit : le composer, le soumettre, et recevoir la décision du circuit.
 *
 * <p>Approuver le programme valide d'un coup les audits qu'il porte. Le renvoyer les laisse
 * planifiés : ils se corrigent, puis le programme se soumet de nouveau.</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProgrammeAuditService {

    private static final String QUOI = "programme d'audit";

    private final ProgrammeAuditRepository depot;
    private final AuditRepository depotDesAudits;
    private final AuditService audits;
    private final CodificationDocumentService codification;
    private final CircuitsDeLAudit circuits;
    private final JournalDeLAudit journal;
    private final VisibiliteDesAudits visibilite;
    private final ApplicationEventPublisher evenements;

    /** Le registre paginé en base ; tri par année descendante par défaut. */
    @Transactional(readOnly = true)
    public Page<ProgrammeAuditDto> lister(Pageable pageable) {
        Page<ProgrammeAudit> page = depot.findAll(
                ProgrammeAuditSpecification.de(Perimetre.exigerUneDirection()),
                Filtres.ordonnee(pageable, Sort.by(Sort.Direction.DESC, "annee"), CHAMPS_TRIABLES));
        return page.map(this::versDto);
    }

    /** Les champs sur lesquels le tri se laisse demander ; les autres se replient sur l'année descendante. */
    private static final Set<String> CHAMPS_TRIABLES = Set.of("reference", "annee", "intitule", "statut",
            "soumisLe", "approuveLe", "approuvePar", "version");

    @Transactional(readOnly = true)
    public ProgrammeAuditDto lire(UUID id) {
        return versDto(sienOuRien(id));
    }

    @Transactional
    public ProgrammeAuditDto creer(ProgrammeAuditDto saisie) {
        UUID directionId = Perimetre.exigerUneDirection();
        if (depot.existsByDirectionIdAndAnnee(directionId, saisie.getAnnee())) {
            throw new BusinessException("Votre direction a déjà un programme d'audit pour " + saisie.getAnnee() + ".",
                    HttpStatus.CONFLICT);
        }
        ProgrammeAudit programme = ProgrammeAudit.builder()
                .reference(codification.genererReference(CodificationDocumentService.PROGRAMME_AUDIT))
                .annee(saisie.getAnnee()).build();
        recopier(saisie, programme);
        return versDto(depot.save(programme));
    }

    /** Son intitulé et ses objectifs ; l'année, qui l'identifie, ne change pas. */
    @Transactional
    public ProgrammeAuditDto modifier(UUID id, ProgrammeAuditDto saisie) {
        ProgrammeAudit programme = sienOuRien(id);
        programme.exigerModifiable();
        recopier(saisie, programme);
        return versDto(depot.save(programme));
    }

    private static void recopier(ProgrammeAuditDto saisie, ProgrammeAudit programme) {
        programme.setIntitule(saisie.getIntitule() == null || saisie.getIntitule().isBlank()
                ? "Programme d'audit " + programme.getAnnee() : saisie.getIntitule().strip());
        programme.setObjectifs(saisie.getObjectifs());
    }

    /** Les audits du programme, en entier : un audit absent de la liste en sort. */
    @Transactional
    public ProgrammeAuditDto composer(UUID id, List<UUID> auditIds) {
        ProgrammeAudit programme = sienOuRien(id);
        programme.exigerModifiable();
        List<Audit> retenus = auditIds.stream().filter(Objects::nonNull).distinct().map(audits::sienOuRien).toList();
        for (Audit audit : retenus) {
            if (audit.getProgramme() != null && !audit.getProgramme().getId().equals(id)) {
                throw new BusinessException("L'audit " + audit.getReference() + " figure déjà au programme "
                        + audit.getProgramme().getReference() + ".", HttpStatus.CONFLICT);
            }
            exigerDansLAnnee(programme, audit.getReference(), audit.getDateDebutPrevue());
        }
        for (Audit sorti : depotDesAudits.findAllByProgrammeIdOrderByDateDebutPrevueAsc(id)) {
            if (retenus.stream().noneMatch(a -> a.getId().equals(sorti.getId()))) {
                sorti.setProgramme(null);
                depotDesAudits.save(sorti);
            }
        }
        retenus.forEach(audit -> {
            audit.setProgramme(programme);
            depotDesAudits.save(audit);
        });
        return versDto(programme, retenus);
    }

    static void exigerDansLAnnee(ProgrammeAudit programme, String reference, java.time.LocalDate debut) {
        if (debut != null && debut.getYear() != programme.getAnnee()) {
            throw new BusinessException("L'audit " + reference + " débute en " + debut.getYear()
                    + " : il n'est pas du programme " + programme.getAnnee() + ".", HttpStatus.CONFLICT);
        }
    }

    /**
     * Envoie le programme à l'approbation.
     *
     * <p>Chaque audit encore planifié est contrôlé ici, dates et équipe : l'approbation les valide
     * tous, et l'approbateur n'a pas à découvrir après coup qu'un auditeur était pris ailleurs.</p>
     */
    @Transactional
    public ProgrammeAuditDto soumettre(UUID id) {
        ProgrammeAudit programme = sienOuRien(id);
        programme.exigerModifiable();
        List<Audit> portes = depotDesAudits.findAllByProgrammeIdOrderByDateDebutPrevueAsc(id).stream()
                .filter(a -> a.getStatut() != StatutAudit.ANNULE).toList();
        if (portes.isEmpty()) {
            throw new BusinessException("Le programme " + programme.getReference() + " ne porte encore aucun audit.",
                    HttpStatus.CONFLICT);
        }
        portes.stream().filter(a -> a.getStatut() == StatutAudit.PLANIFIE).forEach(a -> {
            exigerDansLAnnee(programme, a.getReference(), a.getDateDebutPrevue());
            a.exigerDatesEtResponsable();
            audits.verifierLEquipe(a);
        });
        programme.soumettre();
        depot.save(programme);
        circuits.soumettre(id, CircuitsDeLAudit.PROGRAMME, programme.getReference(), programme.getDirectionId(),
                CourrielsDAudit.description("intitule", programme.getIntitule(),
                        "nombreAudits", String.valueOf(portes.size()), "createur", SecurityUtils.getAuteurNom()));
        portes.forEach(a -> journal.acte(a, JournalDeLAudit.PROGRAMME, ActionJournal.SOUMISSION));
        return versDto(programme, portes);
    }

    /** La décision du circuit. Rejouée, elle ne trouve plus le programme en approbation et s'arrête. */
    @Transactional
    public void surDecision(UUID id, DecisionDuCircuit decision) {
        ProgrammeAudit programme = depot.findById(id).orElse(null);
        if (programme == null || programme.getStatut() != StatutProgramme.EN_APPROBATION || !decision.termine()) {
            log.info("Décision du circuit sur le programme {} sans effet : {}.", id,
                    programme == null ? "introuvable" : programme.getStatut());
            return;
        }
        List<Audit> portes = depotDesAudits.findAllByProgrammeIdOrderByDateDebutPrevueAsc(id);
        if (!decision.approuve()) {
            programme.renvoyer(decision.commentaire());
            depot.save(programme);
            portes.forEach(a -> journal.acte(a, JournalDeLAudit.PROGRAMME, ActionJournal.RENVOI, decision.commentaire()));
            return;
        }
        programme.approuver(decision.auteurNom(), decision.commentaire());
        depot.save(programme);
        for (Audit audit : portes) {
            journal.acte(audit, JournalDeLAudit.PROGRAMME, ActionJournal.APPROBATION, decision.commentaire());
            if (audit.getStatut() == StatutAudit.PLANIFIE) {
                audit.valider();
                depotDesAudits.save(audit);
                evenements.publishEvent(new AnnoncesDeLAudit.Annonce(audit.getId(), AnnoncesDeLAudit.Geste.VALIDATION));
            }
        }
    }

    ProgrammeAudit sienOuRien(UUID id) {
        return Perimetre.sienneOuRien(depot, id, QUOI);
    }

    private ProgrammeAuditDto versDto(ProgrammeAudit p) {
        return versDto(p, depotDesAudits.findAllByProgrammeIdOrderByDateDebutPrevueAsc(p.getId()));
    }

    private ProgrammeAuditDto versDto(ProgrammeAudit p, List<Audit> portes) {
        return ProgrammeAuditDto.builder().id(p.getId()).reference(p.getReference()).annee(p.getAnnee())
                .intitule(p.getIntitule()).objectifs(p.getObjectifs()).version(p.getVersion()).statut(p.getStatut())
                .observation(p.getObservation()).soumisLe(p.getSoumisLe()).approuveLe(p.getApprouveLe())
                .approuvePar(p.getApprouvePar())
                .audits(portes.stream().filter(visibilite::voit).map(ProgrammeAuditService::resume).toList()).build();
    }

    static AuditResumeDto resume(Audit a) {
        return AuditResumeDto.builder().id(a.getId()).reference(a.getReference()).processusId(a.getProcessusId())
                .dateDebutPrevue(a.getDateDebutPrevue()).dateFinPrevue(a.getDateFinPrevue()).statut(a.getStatut()).build();
    }
}
