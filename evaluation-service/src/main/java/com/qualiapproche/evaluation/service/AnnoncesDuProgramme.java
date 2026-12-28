package com.qualiapproche.evaluation.service;

import com.qualiapproche.common.messagerie.Courriels;
import com.qualiapproche.evaluation.entities.Audit;
import com.qualiapproche.evaluation.entities.RapportGlobal;
import com.qualiapproche.evaluation.repository.AuditRepository;
import com.qualiapproche.evaluation.repository.RapportGlobalRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Qui apprend qu'une modification du programme s'applique, ou qu'un rapport est diffusé.
 *
 * <p>Le circuit prévient déjà l'approbateur et le demandeur. Restent ceux que la décision touche :
 * l'équipe d'audit, l'auditeur remplacé compris, les pilotes des processus audités et, pour un
 * rapport, la direction. Après le commit : un annuaire muet ne défait pas la décision.</p>
 */
@Slf4j
@Component
public class AnnoncesDuProgramme {

    /**
     * Un audit changé par une modification approuvée.
     *
     * @param avant          les comptes de l'équipe d'avant
     * @param apres          ceux de la nouvelle ; vide si l'audit est annulé
     * @param ancienProcessus le processus audité d'avant, dont le pilote doit aussi l'apprendre
     */
    public record AuditModifie(UUID auditId, Set<String> avant, Set<String> apres, UUID ancienProcessus, String changement,
                               String motif) {
    }

    /** Un rapport approuvé, donc diffusé. */
    public record RapportDiffuse(UUID rapportId) {
    }

    private record Envoi(AnnoncesDeLAudit.Destinataire a, String sujet, String titre, String paragraphe,
                         Map<String, String> lignes, UUID auditId) {
    }

    private static final String PILOTE = AnnoncesDeLAudit.PILOTE;

    private final AuditRepository audits;
    private final RapportGlobalRepository rapports;
    private final AnnoncesDeLAudit annuaire;
    private final Courriels courriels;
    private final String lienAudit;
    private final TransactionTemplate lecture;

    public AnnoncesDuProgramme(AuditRepository audits, RapportGlobalRepository rapports, AnnoncesDeLAudit annuaire,
                               Courriels courriels, @Value("${qualisira.audit.lien-audit:}") String lienAudit,
                               PlatformTransactionManager transactions) {
        this.audits = audits;
        this.rapports = rapports;
        this.annuaire = annuaire;
        this.courriels = courriels;
        this.lienAudit = lienAudit;
        this.lecture = new TransactionTemplate(transactions);
        this.lecture.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.lecture.setReadOnly(true);
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void surModification(AuditModifie modification) {
        envoyer("modification de l'audit " + modification.auditId(), () -> preparer(modification));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void surDiffusion(RapportDiffuse diffusion) {
        envoyer("diffusion du rapport " + diffusion.rapportId(), () -> preparer(diffusion));
    }

    private void envoyer(String quoi, java.util.function.Supplier<List<Envoi>> preparation) {
        try {
            List<Envoi> envois = lecture.execute(s -> preparation.get());
            for (Envoi e : envois == null ? List.<Envoi>of() : envois) {
                courriels.envoyerGabarit(e.a().email(), null, e.sujet(), CourrielsDAudit.information(e.a().nom(), e.a().titre(),
                        e.titre(), e.paragraphe(), e.lignes(),
                        lienAudit.isBlank() ? null : lienAudit.replace("{id}", e.auditId().toString())), "programme-audit");
            }
        } catch (Exception ex) {
            log.error("Annonce de la {} non envoyée : {}", quoi, ex.getMessage());
        }
    }

    private List<Envoi> preparer(AuditModifie m) {
        Audit audit = audits.findById(m.auditId()).orElse(null);
        if (audit == null) {
            return List.of();
        }
        Map<String, AnnoncesDeLAudit.Destinataire> uniques = new LinkedHashMap<>();
        Set<String> remplaces = new java.util.LinkedHashSet<>(m.avant());
        remplaces.removeAll(m.apres());
        boolean annule = m.apres().isEmpty();
        retenir(uniques, annuaire.personnes(m.apres(), AnnoncesDeLAudit.EQUIPE));
        List<AnnoncesDeLAudit.Destinataire> sortants = annuaire.personnes(remplaces, AnnoncesDeLAudit.EQUIPE);
        Set<String> adressesSortantes = new java.util.HashSet<>();
        if (!annule) {
            sortants.stream().filter(d -> d.email() != null).forEach(d -> adressesSortantes.add(d.email().toLowerCase()));
        }
        retenir(uniques, sortants);
        retenir(uniques, annuaire.pilotesDe(audit.getProcessusId()));
        if (m.ancienProcessus() != null && !m.ancienProcessus().equals(audit.getProcessusId())) {
            retenir(uniques, annuaire.pilotesDe(m.ancienProcessus()));
        }
        Map<String, String> lignes = new LinkedHashMap<>();
        lignes.put("Audit", audit.getReference());
        lignes.put("Changement", m.changement());
        lignes.put("Motif", m.motif());
        List<Envoi> envois = new ArrayList<>();
        uniques.forEach((adresse, d) -> {
            boolean remplace = adressesSortantes.contains(adresse);
            String paragraphe = remplace ? "Vous ne faites plus partie de l'équipe de l'audit " + audit.getReference() + "."
                    : annule ? "L'audit " + audit.getReference() + " est annulé."
                    : "L'audit " + audit.getReference() + ", qui vous concerne, a été modifié.";
            envois.add(new Envoi(d, "Audit " + audit.getReference() + (annule ? " annulé" : " modifié"),
                    "Le programme d'audit a changé", paragraphe, lignes, audit.getId()));
        });
        return envois;
    }

    /** À chaque pilote, les seuls audits de ses processus ; à la direction, tous. */
    private List<Envoi> preparer(RapportDiffuse r) {
        RapportGlobal rapport = rapports.findById(r.rapportId()).orElse(null);
        List<Audit> couverts = audits.findAllByRapportGlobalIdOrderByDateDebutPrevueAsc(r.rapportId());
        if (rapport == null || couverts.isEmpty()) {
            return List.of();
        }
        Map<String, AnnoncesDeLAudit.Destinataire> qui = new LinkedHashMap<>();
        Map<String, List<Audit>> lesSiens = new LinkedHashMap<>();
        for (AnnoncesDeLAudit.Destinataire d : annuaire.directionDe(rapport.getDirectionId())) {
            if (d.email() != null && qui.putIfAbsent(d.email().toLowerCase(), d) == null) {
                lesSiens.put(d.email().toLowerCase(), couverts);
            }
        }
        for (Audit audit : couverts) {
            for (AnnoncesDeLAudit.Destinataire d : annuaire.pilotesDe(audit.getProcessusId())) {
                if (d.email() == null) {
                    continue;
                }
                String adresse = d.email().toLowerCase();
                if (qui.putIfAbsent(adresse, d) == null) {
                    lesSiens.put(adresse, new ArrayList<>());
                }
                if (PILOTE.equals(qui.get(adresse).titre())) {
                    lesSiens.get(adresse).add(audit);
                }
            }
        }
        List<Envoi> envois = new ArrayList<>();
        qui.forEach((adresse, d) -> {
            List<Audit> siens = lesSiens.get(adresse);
            Map<String, String> lignes = new LinkedHashMap<>();
            lignes.put("Rapport", rapport.getReference());
            lignes.put(siens.size() > 1 ? "Audits" : "Audit",
                    String.join(", ", siens.stream().map(Audit::getReference).toList()));
            envois.add(new Envoi(d, "Rapport d'audit " + rapport.getReference() + " diffusé", "Un rapport d'audit est disponible",
                    PILOTE.equals(d.titre()) ? "Le rapport d'audit est approuvé. Vous pouvez en consulter la partie qui concerne"
                            + " vos processus." : "Le rapport d'audit est approuvé et disponible.", lignes, siens.get(0).getId()));
        });
        return envois;
    }

    private static void retenir(Map<String, AnnoncesDeLAudit.Destinataire> uniques, List<AnnoncesDeLAudit.Destinataire> liste) {
        liste.stream().filter(d -> d.email() != null).forEach(d -> uniques.putIfAbsent(d.email().toLowerCase(), d));
    }
}
