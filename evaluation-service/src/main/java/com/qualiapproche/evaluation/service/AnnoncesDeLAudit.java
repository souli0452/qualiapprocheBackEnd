package com.qualiapproche.evaluation.service;

import com.qualiapproche.common.messagerie.Courriels;
import com.qualiapproche.evaluation.client.AnnuaireClient;
import com.qualiapproche.evaluation.client.StructuresClient;
import com.qualiapproche.evaluation.entities.Audit;
import com.qualiapproche.evaluation.entities.Auditeur;
import com.qualiapproche.evaluation.entities.PlanAudit;
import com.qualiapproche.evaluation.repository.AuditRepository;
import com.qualiapproche.evaluation.repository.PlanAuditRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * Les courriels qui annoncent un audit validé et un plan partagé, et la liste de leurs
 * destinataires, que l'écran montre avant le geste.
 *
 * <p>« Valider et notifier » et « Partager avec l'audité » ne prévenaient personne par courriel,
 * et l'écran ne disait pas qui le serait (recette du 17 oct. 2026, observation 14). L'audit validé
 * s'annonce à l'équipe d'audit et aux pilotes du processus audité ; le plan partagé, aux pilotes.</p>
 *
 * <p>Comme pour la publication des constats : après le commit, jamais pendant, et sans défaire le
 * geste si l'annuaire ou la messagerie font défaut — le journal le dit.</p>
 */
@Slf4j
@Component
public class AnnoncesDeLAudit {

    static final String ROLE_PILOTE = NotificationDuPilote.ROLE_PILOTE;
    private static final DateTimeFormatter JOUR = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    /** Ce qui s'annonce. */
    public enum Geste { VALIDATION, PARTAGE_PLAN }

    /** L'événement publié par le service, traité après commit. */
    public record Annonce(UUID auditId, Geste geste) {
    }

    /** Un destinataire : son nom et son adresse, et à quel titre il est prévenu. */
    public record Destinataire(String nom, String email, String titre) {
    }

    private final AuditRepository audits;
    private final PlanAuditRepository plans;
    private final AnnuaireClient annuaire;
    private final StructuresClient structures;
    private final Courriels courriels;
    private final String lienAudit;
    private final TransactionTemplate lecture;

    public AnnoncesDeLAudit(AuditRepository audits, PlanAuditRepository plans, AnnuaireClient annuaire, StructuresClient structures,
                            Courriels courriels,
                            @Value("${qualisira.audit.lien-audit:}") String lienAudit,
                            PlatformTransactionManager transactions) {
        this.audits = audits;
        this.plans = plans;
        this.annuaire = annuaire;
        this.structures = structures;
        this.courriels = courriels;
        this.lienAudit = lienAudit;
        this.lecture = new TransactionTemplate(transactions);
        this.lecture.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.lecture.setReadOnly(true);
    }

    /** Qui sera prévenu de ce geste sur cet audit : l'écran le montre dans sa confirmation. */
    public List<Destinataire> destinataires(Audit audit, Geste geste) {
        List<Destinataire> liste = new ArrayList<>();
        if (geste == Geste.VALIDATION) {
            // Chacun à son titre : le courriel doit dire qui conduit l'audit et qui l'accompagne.
            // Le responsable d'abord : cité aussi parmi les membres, il garde ce titre.
            ajouter(liste, Stream.ofNullable(audit.getResponsableEquipe()), RESPONSABLE_EQUIPE);
            ajouter(liste, audit.getMembresEquipe().stream(), AUDITEUR);
        }
        if (audit.getProcessusId() != null) {
            pilotes(audit.getProcessusId()).forEach(p -> liste.add(new Destinataire(p.nom(), p.email(), "Pilote du processus audité")));
        }
        // Une même personne, deux titres : un seul courriel.
        Map<String, Destinataire> uniques = new LinkedHashMap<>();
        liste.forEach(d -> uniques.putIfAbsent(d.email() == null ? d.nom() : d.email().toLowerCase(), d));
        return new ArrayList<>(uniques.values());
    }

    /** Le plan de cet audit trouverait-il un pilote à qui être envoyé ? */
    public boolean unPiloteEstJoignable(Audit audit) {
        return destinataires(audit, Geste.PARTAGE_PLAN).stream().anyMatch(d -> d.email() != null);
    }

    /** Les comptes des pilotes du processus audité ; vide si l'annuaire ne répond pas. */
    public java.util.Set<String> idsDesPilotes(Audit audit) {
        return audit.getProcessusId() == null ? java.util.Set.of() : pilotes(audit.getProcessusId()).stream()
                .map(Personne::id).filter(java.util.Objects::nonNull).collect(java.util.stream.Collectors.toSet());
    }

    /** Ces comptes, tels que l'annuaire les connaît ; un compte introuvable est passé. */
    public List<Destinataire> personnes(java.util.Collection<String> ids, String titre) {
        return ids.stream().map(this::personne).filter(p -> p != null)
                .map(p -> new Destinataire(p.nom(), p.email(), titre)).toList();
    }

    public List<Destinataire> pilotesDe(UUID processusId) {
        return processusId == null ? List.of() : pilotes(processusId).stream()
                .map(p -> new Destinataire(p.nom(), p.email(), PILOTE)).toList();
    }

    /** La direction générale, destinataire des rapports diffusés. */
    public List<Destinataire> directionDe(UUID directionId) {
        return directionId == null ? List.of() : porteurs("DIRECTION", directionId).stream()
                .map(p -> new Destinataire(p.nom(), p.email(), "Direction")).toList();
    }

    private void ajouter(List<Destinataire> liste, Stream<Auditeur> auditeurs, String titre) {
        auditeurs.map(Auditeur::getUtilisateurId).distinct()
                .map(this::personne).filter(p -> p != null)
                .forEach(p -> liste.add(new Destinataire(p.nom(), p.email(), titre)));
    }

    /** Le titre d'un membre de l'équipe qui n'en est pas le responsable. */
    static final String AUDITEUR = "Auditeur associé";

    /** Les libellés de rôle que l'écran propose pour un rappel d'échéance (règles de notification). */
    static final String EQUIPE = "Équipe d'audit";
    static final String RESPONSABLE_EQUIPE = "Responsable d'équipe";
    static final String PILOTE = "Pilote du processus audité";
    static final String RESPONSABLE_QUALITE = "Responsable qualité";

    /**
     * Qui reçoit le rappel d'une règle de notification sur cet audit.
     *
     * <p>La règle porte des libellés de rôle, tels que l'écran les propose, ou des adresses : chaque
     * libellé devient les personnes qui le portent pour cet audit, chaque adresse un destinataire
     * tel quel. Un libellé inconnu est journalisé et ignoré. Une même personne n'est prévenue
     * qu'une fois.</p>
     */
    public List<Destinataire> destinatairesDuRappel(Audit audit, String destinataires) {
        List<Destinataire> liste = new ArrayList<>();
        if (destinataires == null || destinataires.isBlank()) {
            return liste;
        }
        for (String brut : destinataires.split(",")) {
            String d = brut.strip();
            if (d.isEmpty()) {
                continue;
            }
            if (d.contains("@")) {
                liste.add(new Destinataire(null, d, "Destinataire de la règle"));
            } else if (d.equalsIgnoreCase(EQUIPE)) {
                Stream.concat(Stream.ofNullable(audit.getResponsableEquipe()), audit.getMembresEquipe().stream())
                        .map(Auditeur::getUtilisateurId).distinct()
                        .map(this::personne).filter(p -> p != null)
                        .forEach(p -> liste.add(new Destinataire(p.nom(), p.email(), EQUIPE)));
            } else if (d.equalsIgnoreCase(RESPONSABLE_EQUIPE)) {
                Stream.ofNullable(audit.getResponsableEquipe()).map(Auditeur::getUtilisateurId)
                        .map(this::personne).filter(p -> p != null)
                        .forEach(p -> liste.add(new Destinataire(p.nom(), p.email(), RESPONSABLE_EQUIPE)));
            } else if (d.equalsIgnoreCase(PILOTE)) {
                if (audit.getProcessusId() != null) {
                    porteurs(ROLE_PILOTE, audit.getProcessusId())
                            .forEach(p -> liste.add(new Destinataire(p.nom(), p.email(), PILOTE)));
                }
            } else if (d.equalsIgnoreCase(RESPONSABLE_QUALITE)) {
                if (audit.getDirectionId() != null) {
                    porteurs(com.qualiapproche.common.utils.RolesPlateforme.RESPONSABLE_QUALITE, audit.getDirectionId())
                            .forEach(p -> liste.add(new Destinataire(p.nom(), p.email(), RESPONSABLE_QUALITE)));
                }
            } else {
                log.warn("Destinataire de rappel « {} » inconnu : ignoré pour {}.", d, audit.getReference());
            }
        }
        Map<String, Destinataire> uniques = new LinkedHashMap<>();
        liste.forEach(x -> uniques.putIfAbsent(x.email() == null ? x.nom() : x.email().toLowerCase(), x));
        return new ArrayList<>(uniques.values());
    }

    /**
     * Envoie le rappel d'une règle de notification sur cet audit : un courriel par destinataire
     * qui a une adresse, déposé dans la boîte d'envoi — donc dans la transaction de la ronde, et
     * retenté par le courtier jusqu'à être remis.
     *
     * @return le nombre de courriels déposés
     */
    public int rappeler(Audit audit, String libelleRegle, int delaiJours, String destinataires) {
        Map<String, Object> commun = new HashMap<>();
        commun.put("reference", audit.getReference());
        commun.put("processus", libelleDuProcessus(audit.getProcessusId()));
        commun.put("debut", audit.getDateDebutPrevue() == null ? null : audit.getDateDebutPrevue().format(JOUR));
        commun.put("fin", audit.getDateFinPrevue() == null ? null : audit.getDateFinPrevue().format(JOUR));
        commun.put("delaiJours", delaiJours);
        commun.put("regle", libelleRegle);
        commun.put("lien", lienAudit.isBlank() ? null : lienAudit.replace("{id}", audit.getId().toString()));
        String sujet = "Rappel — l'audit " + audit.getReference() + " démarre dans " + delaiJours
                + (delaiJours > 1 ? " jours" : " jour");
        int deposes = 0;
        for (Destinataire d : destinatairesDuRappel(audit, destinataires)) {
            if (d.email() == null) {
                continue;
            }
            courriels.envoyerGabarit(d.email(), null, sujet, CourrielsDAudit.rappel(
                    d.nom() == null ? "Madame, Monsieur" : d.nom(), d.titre(), libelleRegle,
                    (String) commun.get("reference"), (String) commun.get("processus"), (String) commun.get("debut"),
                    (String) commun.get("fin"), delaiJours, (String) commun.get("lien")), "rappel-echeance-audit");
            deposes++;
        }
        return deposes;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void apresLeGeste(Annonce annonce) {
        try {
            annoncer(annonce);
        } catch (Exception e) {
            log.error("L'annonce {} de l'audit {} n'a pas pu partir : {}", annonce.geste(), annonce.auditId(), e.getMessage());
        }
    }

    void annoncer(Annonce annonce) {
        Map<String, Object> commun = lecture.execute(s -> audits.findById(annonce.auditId()).map(audit -> {
            Map<String, Object> v = new HashMap<>();
            v.put("reference", audit.getReference());
            v.put("processus", libelleDuProcessus(audit.getProcessusId()));
            v.put("debut", audit.getDateDebutPrevue() == null ? null : audit.getDateDebutPrevue().format(JOUR));
            v.put("fin", audit.getDateFinPrevue() == null ? null : audit.getDateFinPrevue().format(JOUR));
            v.put("referencePlan", plans.findByAuditId(audit.getId()).map(PlanAudit::getReference).orElse(null));
            v.put("lien", lienAudit.isBlank() ? null : lienAudit.replace("{id}", audit.getId().toString()));
            v.put("destinataires", destinataires(audit, annonce.geste()));
            return v;
        }).orElse(null));
        if (commun == null) {
            return;
        }
        @SuppressWarnings("unchecked")
        List<Destinataire> destinataires = (List<Destinataire>) commun.remove("destinataires");
        String sujet = annonce.geste() == Geste.VALIDATION
                ? "Audit " + commun.get("reference") + " validé — " + commun.get("processus")
                : "Audit " + commun.get("reference") + " — plan d'audit partagé";
        for (Destinataire d : destinataires) {
            if (d.email() == null) {
                continue;
            }
            try {
                courriels.envoyerGabarit(d.email(), null, sujet, CourrielsDAudit.annonce(annonce.geste(), d.nom(),
                        d.titre(), (String) commun.get("reference"), (String) commun.get("processus"),
                        (String) commun.get("debut"), (String) commun.get("fin"), (String) commun.get("referencePlan"),
                        (String) commun.get("lien")), "annonce-audit");
            } catch (Exception e) {
                log.error("Annonce {} de {} à {} non déposée : {}", annonce.geste(), commun.get("reference"), d.email(), e.getMessage());
            }
        }
    }

    private record Personne(String id, String nom, String email) {
    }

    private Personne personne(String utilisateurId) {
        if (utilisateurId == null) {
            return null;
        }
        try {
            Map<String, Object> u = annuaire.utilisateur(utilisateurId);
            return u == null ? null : new Personne(utilisateurId, nom(u), texte(u.get("email")));
        } catch (Exception e) {
            log.warn("Annuaire injoignable pour l'utilisateur {} : {}", utilisateurId, e.getMessage());
            return null;
        }
    }

    private List<Personne> pilotes(UUID processusId) {
        return porteurs(ROLE_PILOTE, processusId);
    }

    private List<Personne> porteurs(String role, UUID structureId) {
        try {
            Map<String, Object> reponse = annuaire.porteursDuRole(role, structureId.toString());
            Object data = reponse == null ? null : reponse.get("data");
            if (!(data instanceof List<?> liste)) {
                return List.of();
            }
            List<Personne> pilotes = new ArrayList<>();
            for (Object element : liste) {
                if (element instanceof Map<?, ?> p) {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> personne = (Map<String, Object>) p;
                    pilotes.add(new Personne(texte(personne.get("userId")), nom(personne),
                            texte(personne.get("email"))));
                }
            }
            return pilotes;
        } catch (Exception e) {
            log.warn("Porteurs du rôle {} dans {} illisibles : {}", role, structureId, e.getMessage());
            return List.of();
        }
    }

    private String libelleDuProcessus(UUID processusId) {
        if (processusId == null) {
            return "—";
        }
        try {
            var structure = structures.structure(processusId);
            if (structure != null) {
                String l = texte(structure.getLibelleLong());
                return l != null ? l : texte(structure.getLibelleCourt()) != null ? texte(structure.getLibelleCourt()) : processusId.toString();
            }
        } catch (Exception e) {
            log.warn("Libellé du processus {} illisible : {}", processusId, e.getMessage());
        }
        return processusId.toString();
    }

    private static String nom(Map<String, Object> u) {
        String complet = texte(u.get("nomComplet"));
        if (complet == null) {
            complet = texte(u.get("fullName"));
        }
        if (complet != null) {
            return complet;
        }
        String compose = ((texte(u.get("firstName")) == null ? "" : texte(u.get("firstName"))) + " "
                + (texte(u.get("lastName")) == null ? "" : texte(u.get("lastName")))).trim();
        return compose.isEmpty() ? "Madame, Monsieur" : compose;
    }

    private static String texte(Object valeur) {
        return valeur == null || valeur.toString().isBlank() ? null : valeur.toString().strip();
    }
}
