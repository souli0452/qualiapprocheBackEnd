package com.qualiapproche.evaluation.service;

import com.qualiapproche.common.exception.BusinessException;
import com.qualiapproche.common.spec.Filtres;
import com.qualiapproche.common.utils.SecurityUtils;
import com.qualiapproche.evaluation.dto.EtapeDuCircuitDto;
import com.qualiapproche.evaluation.dto.RapportGlobalDto;
import com.qualiapproche.evaluation.dto.VisaDuRapportDto;
import com.qualiapproche.evaluation.entities.Audit;
import com.qualiapproche.evaluation.entities.RapportGlobal;
import com.qualiapproche.evaluation.entities.Signature;
import com.qualiapproche.evaluation.enumeration.ActionJournal;
import com.qualiapproche.evaluation.enumeration.StatutAudit;
import com.qualiapproche.evaluation.enumeration.StatutConstat;
import com.qualiapproche.evaluation.enumeration.StatutRapportGlobal;
import com.qualiapproche.evaluation.enumeration.StatutSignature;
import com.qualiapproche.evaluation.repository.AuditRepository;
import com.qualiapproche.evaluation.repository.ConstatRepository;
import com.qualiapproche.evaluation.repository.RapportGlobalRepository;
import com.qualiapproche.evaluation.repository.RapportGlobalSpecification;
import com.qualiapproche.evaluation.repository.SignatureRepository;
import com.qualiapproche.storage.RenduDocument;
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
import java.util.stream.Collectors;

/**
 * Le rapport d'un ou de plusieurs audits : l'élaborer, le soumettre au circuit, le diffuser.
 *
 * <p>Un pilote n'en reçoit que la part de ses processus, et seulement une fois le rapport diffusé.</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RapportGlobalService {

    private final RapportGlobalRepository depot;
    private final AuditRepository depotDesAudits;
    private final AuditService audits;
    private final SignatureRepository signatures;
    private final ConstatRepository constats;
    private final CodificationDocumentService codification;
    private final CircuitsDeLAudit circuits;
    private final DocumentsAuditService documents;
    private final VisibiliteDesAudits visibilite;
    private final JournalDeLAudit journal;
    private final ApplicationEventPublisher evenements;

    /** Qui vérifiera et approuvera, dans l'ordre : la règle se lit avant même le premier audit. */
    public List<EtapeDuCircuitDto> circuit() {
        return circuits.etapes(CircuitsDeLAudit.RAPPORT);
    }

    /**
     * Les rapports de la direction, paginés en base ; pour un pilote, seuls ceux qui couvrent un
     * audit lisible. Tri par date de création descendante par défaut.
     */
    @Transactional(readOnly = true)
    public Page<RapportGlobalDto> lister(Pageable pageable) {
        Page<RapportGlobal> page = depot.findAll(
                visibilite.restreindreLesRapports(RapportGlobalSpecification.de(Perimetre.exigerUneDirection())),
                Filtres.ordonnee(pageable, Sort.by(Sort.Direction.DESC, "createdAt"), CHAMPS_TRIABLES));
        return page.map(r -> versDto(r, lisibles(r)));
    }

    /** Les champs sur lesquels le tri se laisse demander ; les autres se replient sur la date de création descendante. */
    private static final Set<String> CHAMPS_TRIABLES = Set.of("reference", "intitule", "statut", "etape",
            "soumisLe", "diffuseLe", "createdAt");

    @Transactional(readOnly = true)
    public RapportGlobalDto lire(UUID id) {
        RapportGlobal rapport = sienOuRien(id);
        List<Audit> lisibles = exigerLisible(rapport);
        RapportGlobalDto dto = versDto(rapport, lisibles);
        dto.setSections(lisibles.stream().map(a -> documents.rapport(a.getId())).toList());
        return dto;
    }

    @Transactional(readOnly = true)
    public DocumentsAuditService.Fichier exporter(UUID id, RenduDocument.Format format) {
        RapportGlobal rapport = sienOuRien(id);
        List<Audit> lisibles = exigerLisible(rapport);
        return documents.rapportGlobalEnDocument(rapport, lisibles, estUnExtrait(rapport, lisibles), format);
    }

    @Transactional
    public RapportGlobalDto creer(RapportGlobalDto saisie) {
        Perimetre.exigerUneDirection();
        List<Audit> couverts = audits(saisie.getAuditIds(), null);
        RapportGlobal rapport = RapportGlobal.builder()
                .reference(codification.genererReference(CodificationDocumentService.RAPPORT_AUDIT)).build();
        recopier(saisie, rapport);
        RapportGlobal cree = depot.save(rapport);
        couvrir(cree, couverts);
        couverts.forEach(a -> journal.acte(a, JournalDeLAudit.RAPPORT, ActionJournal.CREATION));
        return versDto(cree, couverts);
    }

    @Transactional
    public RapportGlobalDto modifier(UUID id, RapportGlobalDto saisie) {
        RapportGlobal rapport = sienOuRien(id);
        rapport.exigerModifiable();
        List<Audit> couverts = audits(saisie.getAuditIds(), id);
        recopier(saisie, rapport);
        couvrir(rapport, couverts);
        return versDto(depot.save(rapport), couverts);
    }

    /** Abandonne un rapport encore en élaboration ; ses audits redeviennent libres. */
    @Transactional
    public void supprimer(UUID id) {
        RapportGlobal rapport = sienOuRien(id);
        rapport.exigerModifiable();
        for (Audit audit : couverts(rapport)) {
            journal.acte(audit, JournalDeLAudit.RAPPORT, ActionJournal.SUPPRESSION);
        }
        couvrir(rapport, List.of());
        depotDesAudits.flush();
        depot.delete(rapport);
    }

    /** Envoie le rapport au circuit, une fois chacun de ses audits prêt. */
    @Transactional
    public RapportGlobalDto soumettre(UUID id) {
        RapportGlobal rapport = sienOuRien(id);
        rapport.exigerModifiable();
        List<Audit> couverts = couverts(rapport);
        if (couverts.isEmpty()) {
            throw refus("Le rapport " + rapport.getReference() + " ne couvre aucun audit.");
        }
        if (couverts.size() > 1 && vide(rapport.getSynthese())) {
            throw refus("Rédigez la synthèse commune avant de soumettre un rapport qui couvre plusieurs audits.");
        }
        couverts.forEach(this::exigerPret);
        String premiereEtape = circuits.soumettre(id, CircuitsDeLAudit.RAPPORT, rapport.getReference(), structure(rapport, couverts),
                CourrielsDAudit.description("intitule", rapport.getIntitule(),
                        "audits", couverts.stream().map(Audit::getReference).collect(Collectors.joining(", ")),
                        "createur", SecurityUtils.getAuteurNom()));
        rapport.soumettre(premiereEtape, SecurityUtils.getCurrentUserId(), SecurityUtils.getAuteurNom());
        couverts.forEach(a -> journal.acte(a, JournalDeLAudit.RAPPORT, ActionJournal.SOUMISSION));
        return versDto(depot.save(rapport), couverts);
    }

    /** Un seul processus audité : le dossier est chez lui. Plusieurs : il est à la direction. */
    private static UUID structure(RapportGlobal rapport, List<Audit> couverts) {
        List<UUID> processus = couverts.stream().map(Audit::getProcessusId).distinct().toList();
        return processus.size() == 1 && processus.get(0) != null ? processus.get(0) : rapport.getDirectionId();
    }

    private void exigerPret(Audit audit) {
        if (audit.getStatut() != StatutAudit.EN_COURS) {
            throw refus("Le rapport se soumet pendant l'audit ; " + audit.getReference() + " est " + audit.getStatut() + ".");
        }
        if (constats.countByAuditIdAndStatutIn(audit.getId(), List.of(StatutConstat.PUBLIE)) == 0) {
            throw refus("Aucun constat n'est publié sur " + audit.getReference() + " : le rapport n'a encore rien à faire valider.");
        }
        if (vide(audit.getConclusionsRapport())) {
            throw refus("Les conclusions de " + audit.getReference() + " sont vides : rédigez-les avant de soumettre le rapport.");
        }
    }

    /** Ce que le circuit décide : une étape franchie, l'approbation, qui diffuse, ou un renvoi. */
    @Transactional
    public void surDecision(UUID id, DecisionDuCircuit decision) {
        RapportGlobal rapport = depot.findById(id).orElse(null);
        if (rapport == null || rapport.getStatut() != StatutRapportGlobal.EN_VALIDATION) {
            log.info("Décision du circuit sur le rapport {} sans effet : {}.", id, rapport == null ? "introuvable" : rapport.getStatut());
            return;
        }
        rapport.viser(rapport.getEtape(), decision.favorable(), decision.auteurId(), decision.auteurNom(), decision.commentaire());
        ActionJournal acte;
        if (decision.approuve()) {
            rapport.diffuser();
            acte = ActionJournal.DIFFUSION;
            evenements.publishEvent(new AnnoncesDuProgramme.RapportDiffuse(id));
        } else if (decision.termine()) {
            rapport.renvoyer(decision.commentaire());
            acte = ActionJournal.RENVOI;
        } else {
            rapport.setEtape(decision.etape());
            acte = decision.favorable() ? ActionJournal.VALIDATION : ActionJournal.RENVOI;
        }
        depot.save(rapport);
        couverts(rapport).forEach(a -> journal.acte(a, JournalDeLAudit.RAPPORT, acte, decision.commentaire()));
    }

    /** Les audits à couvrir, chacun libre de l'être. */
    private List<Audit> audits(List<UUID> ids, UUID rapportId) {
        List<Audit> couverts = ids == null ? List.of()
                : ids.stream().filter(Objects::nonNull).distinct().map(audits::sienOuRien).toList();
        if (couverts.isEmpty()) {
            throw new BusinessException("Un rapport couvre au moins un audit.", HttpStatus.BAD_REQUEST);
        }
        for (Audit audit : couverts) {
            RapportGlobal deja = audit.getRapportGlobal();
            if (deja != null && deja.getId().equals(rapportId)) {
                continue;
            }
            if (deja != null) {
                throw refus("L'audit " + audit.getReference() + " est déjà couvert par le rapport " + deja.getReference() + ".");
            }
            if (audit.getStatut().estTermine()) {
                throw refus("L'audit " + audit.getReference() + " est " + audit.getStatut() + " : son rapport est clos.");
            }
            if (audit.getType() != null && audit.getType().isCircuitExterne()) {
                throw refus("Le rapport de " + audit.getReference() + " est signé hors de l'application : chargez le rapport signé.");
            }
            // Un circuit posé à l'ancienne va à son terme ; refusé, il laisse la place.
            List<Signature> circuit = signatures.findAllByAuditIdOrderByOrdreAsc(audit.getId());
            if (!circuit.isEmpty() && circuit.stream().noneMatch(s -> s.getStatut() == StatutSignature.REFUSEE)) {
                throw refus("Le rapport de " + audit.getReference() + " a déjà un circuit de signature : menez-le à son terme.");
            }
        }
        return couverts;
    }

    private void couvrir(RapportGlobal rapport, List<Audit> nouveaux) {
        for (Audit sorti : couverts(rapport)) {
            if (nouveaux.stream().noneMatch(a -> a.getId().equals(sorti.getId()))) {
                sorti.setRapportGlobal(null);
                sorti.setReferenceRapport(null);
                depotDesAudits.save(sorti);
            }
        }
        for (Audit audit : nouveaux) {
            audit.setRapportGlobal(rapport);
            audit.setReferenceRapport(rapport.getReference());
            depotDesAudits.save(audit);
        }
    }

    private static void recopier(RapportGlobalDto saisie, RapportGlobal rapport) {
        if (vide(saisie.getIntitule())) {
            throw new BusinessException("L'intitulé du rapport est obligatoire.", HttpStatus.BAD_REQUEST);
        }
        rapport.setIntitule(saisie.getIntitule().strip());
        rapport.setSynthese(saisie.getSynthese());
        rapport.setRecommandations(saisie.getRecommandations());
        rapport.setConclusions(saisie.getConclusions());
    }

    private List<Audit> couverts(RapportGlobal rapport) {
        return depotDesAudits.findAllByRapportGlobalIdOrderByDateDebutPrevueAsc(rapport.getId());
    }

    private List<Audit> lisibles(RapportGlobal rapport) {
        return couverts(rapport).stream().filter(a -> visibilite.voit(a) && visibilite.voitLeRapport(a)).toList();
    }

    private List<Audit> exigerLisible(RapportGlobal rapport) {
        List<Audit> lisibles = lisibles(rapport);
        if (lisibles.isEmpty() && visibilite.estRestreinte()) {
            throw new BusinessException("Aucun rapport d'audit ne porte cet identifiant : " + rapport.getId(), HttpStatus.NOT_FOUND);
        }
        return lisibles;
    }

    /** Un lecteur restreint n'a que ses audits ; la synthèse commune, qui parle des autres, ne lui est pas servie. */
    private boolean estUnExtrait(RapportGlobal rapport, List<Audit> lisibles) {
        return visibilite.estRestreinte() && lisibles.size() < couverts(rapport).size();
    }

    private RapportGlobal sienOuRien(UUID id) {
        return Perimetre.sienneOuRien(depot, id, "rapport d'audit");
    }

    private RapportGlobalDto versDto(RapportGlobal r, List<Audit> lisibles) {
        boolean extrait = estUnExtrait(r, lisibles);
        return RapportGlobalDto.builder().id(r.getId()).reference(r.getReference()).intitule(r.getIntitule())
                .synthese(extrait ? null : r.getSynthese()).recommandations(extrait ? null : r.getRecommandations())
                .conclusions(extrait ? null : r.getConclusions()).extrait(extrait).statut(r.getStatut()).etape(r.getEtape())
                .motifRenvoi(extrait ? null : r.getMotifRenvoi()).soumisLe(r.getSoumisLe()).diffuseLe(r.getDiffuseLe())
                .auditIds(lisibles.stream().map(Audit::getId).toList())
                .audits(lisibles.stream().map(ProgrammeAuditService::resume).toList())
                .visas(r.getVisas().stream().map(v -> VisaDuRapportDto.builder().etape(v.getEtape()).favorable(v.isFavorable())
                        .auteurId(v.getAuteurId()).auteurNom(v.getAuteurNom()).commentaire(extrait ? null : v.getCommentaire())
                        .viseLe(v.getViseLe()).build()).toList())
                .build();
    }

    private static boolean vide(String texte) {
        return texte == null || texte.isBlank();
    }

    private static BusinessException refus(String message) {
        return new BusinessException(message, HttpStatus.CONFLICT);
    }
}
