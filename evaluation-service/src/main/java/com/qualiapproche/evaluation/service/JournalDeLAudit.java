package com.qualiapproche.evaluation.service;

import com.qualiapproche.evaluation.client.Annuaire;
import com.qualiapproche.evaluation.dto.LigneDeJournalDto;
import com.qualiapproche.evaluation.entities.Audit;
import com.qualiapproche.evaluation.entities.Auditeur;
import com.qualiapproche.evaluation.entities.LigneDeJournal;
import com.qualiapproche.evaluation.entities.PlanAudit;
import com.qualiapproche.evaluation.enumeration.ActionJournal;
import com.qualiapproche.evaluation.repository.LigneDeJournalRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * L'historique d'un audit : rien ne disait ce qui avait changé, ni par qui (rapport
 * d'observations, point 4).
 *
 * <p>Chaque ligne s'écrit dans la transaction de l'acte : l'acte annulé, elle l'est aussi.</p>
 */
@Service
@RequiredArgsConstructor
public class JournalDeLAudit {

    static final String AUDIT = "Audit";
    static final String PLAN = "Plan d'audit";
    static final String RAPPORT = "Rapport";
    static final String PROGRAMME = "Programme d'audit";
    static final String MODIFICATION = "Modification du programme";

    private static final String RESPONSABLE = "Responsable d'équipe";
    private static final String MEMBRES = "Auditeurs associés";
    private static final String PROCESSUS = "Processus audité";
    private static final String DEBUT = "Date de début";
    private static final String FIN = "Date de fin";

    /** Ce qu'une demande de modification du programme peut changer sur un audit. */
    static final List<String> CHAMPS_D_UNE_DEMANDE = List.of(PROCESSUS, DEBUT, FIN, RESPONSABLE, MEMBRES);

    private final LigneDeJournalRepository depot;
    private final Annuaire annuaire;

    /** Un acte entier : validation, démarrage, partage... */
    public void acte(Audit audit, String objet, ActionJournal action) {
        acte(audit, objet, action, null);
    }

    public void acte(Audit audit, String objet, ActionJournal action, String motif) {
        ecrire(audit, objet, action, null, null, null, motif);
    }

    /** Un fichier déposé à la place d'un autre : consigné même sous un nom identique. */
    public void fichier(Audit audit, String objet, String ancien, String nouveau) {
        ecrire(audit, objet, ActionJournal.MODIFICATION, "Fichier", ancien, nouveau, null);
    }

    /** Une ligne par champ changé entre deux relevés ; aucune si rien n'a changé. */
    public void modifications(Audit audit, String objet, Map<String, String> avant, Map<String, String> apres, String motif) {
        apres.forEach((champ, nouvelle) -> {
            String ancienne = avant.get(champ);
            if (!Objects.equals(ancienne, nouvelle)) {
                ecrire(audit, objet, ActionJournal.MODIFICATION, champ, lisible(champ, ancienne), lisible(champ, nouvelle), motif);
            }
        });
    }

    @Transactional(readOnly = true)
    public List<LigneDeJournalDto> de(UUID auditId) {
        return depot.findAllByAuditIdOrderByCreatedAtDesc(auditId).stream().map(LigneDeJournalDto::de).toList();
    }

    /** Ce que porte la fiche de l'audit, champ par champ. À relever avant puis après l'écriture. */
    public static Map<String, String> releve(Audit a) {
        Map<String, String> r = new LinkedHashMap<>();
        r.put("Type d'audit", a.getType() == null ? null : a.getType().getLibelle());
        r.put(PROCESSUS, texte(a.getProcessusId()));
        r.put("Objectifs", texte(a.getObjectifsAudit()));
        r.put("Portée", texte(a.getPorteeAudit()));
        r.put("Critères", texte(a.getCriteresAudit()));
        r.put(DEBUT, texte(a.getDateDebutPrevue()));
        r.put(FIN, texte(a.getDateFinPrevue()));
        r.put("Durée estimée (jours)", texte(a.getDureeEstimeeJours()));
        r.put(RESPONSABLE, a.getResponsableEquipe() == null ? null : a.getResponsableEquipe().getUtilisateurId());
        r.put(MEMBRES, liste(a.getMembresEquipe().stream().map(Auditeur::getUtilisateurId).toList()));
        r.put("Référentiels", liste(a.getReferentiels()));
        r.put("Sites", liste(a.getSiteIds()));
        r.put("Checklists", liste(a.getChecklists().stream().map(c -> c.getNom()).toList()));
        r.put("Domaines RQAP-BF", liste(a.getDomainesRqapbf().stream().map(d -> d.getCode()).toList()));
        r.put("Niveau de risque", texte(a.getNiveauRisque()));
        r.put("Description du risque", texte(a.getDescriptionRisque()));
        r.put("Actions de maîtrise", liste(a.getActionsMaitriseRisques().stream().map(x -> x.getLibelle()
                + (x.getResponsable() == null ? "" : " — " + x.getResponsable())
                + (x.getDelai() == null ? "" : " — " + x.getDelai())).toList()));
        r.put("Organisme externe", texte(a.getOrganismeExterne()));
        return r;
    }

    /** La part rédigée du rapport. */
    public static Map<String, String> releveDuRapport(Audit a) {
        Map<String, String> r = new LinkedHashMap<>();
        r.put("Conclusions", texte(a.getConclusionsRapport()));
        r.put("Recommandations", texte(a.getRecommandationsRapport()));
        r.put("Rubriques ajoutées", a.getRubriquesRapport().isEmpty() ? null : a.getRubriquesRapport().stream()
                .map(x -> x.getTitre() + " : " + (x.getContenu() == null ? "" : x.getContenu()))
                .collect(Collectors.joining("\n")));
        return r;
    }

    /** Le plan, son programme compris : une activité par ligne. */
    public static Map<String, String> releveDuPlan(PlanAudit p) {
        Map<String, String> r = new LinkedHashMap<>();
        r.put("Objectifs", texte(p.getObjectifs()));
        r.put("Portée", texte(p.getPortee()));
        r.put("Critères", texte(p.getCriteres()));
        r.put("Méthodes", liste(p.getMethodesAudit()));
        r.put("Lieu", texte(p.getLieu()));
        r.put("Langue", texte(p.getLangue()));
        r.put("Moyens", texte(p.getMoyensNecessaires()));
        r.put("Programme détaillé", p.getActivites().isEmpty() ? null : p.getActivites().stream()
                .map(a -> java.util.stream.Stream.of(a.getJour(), a.getHoraireDebut(), a.getHoraireFin(), a.getLibelleActivite(),
                        a.getProcessusConcerne(), a.getAuditeur(), a.getPersonnesAuditees())
                        .map(v -> v == null || v.toString().isBlank() ? "—" : v.toString().strip())
                        .collect(Collectors.joining(" · ")))
                .sorted().collect(Collectors.joining("\n")));
        return r;
    }

    /** Les noms ne se demandent à l'annuaire que pour un champ qui a changé. */
    private String lisible(String champ, String valeur) {
        if (valeur == null) {
            return null;
        }
        return switch (champ) {
            case RESPONSABLE, MEMBRES -> java.util.Arrays.stream(valeur.split(", ")).map(annuaire::personne)
                    .collect(Collectors.joining(", "));
            case PROCESSUS -> annuaire.structure(UUID.fromString(valeur));
            default -> valeur;
        };
    }

    private void ecrire(Audit audit, String objet, ActionJournal action, String champ, String ancienne, String nouvelle,
                        String motif) {
        LigneDeJournal ligne = new LigneDeJournal();
        ligne.setDirectionId(audit.getDirectionId());
        ligne.setAuditId(audit.getId());
        ligne.setAuditReference(audit.getReference());
        ligne.setObjet(objet);
        ligne.setAction(action);
        ligne.setChamp(champ);
        ligne.setAncienneValeur(ancienne);
        ligne.setNouvelleValeur(nouvelle);
        ligne.setMotif(motif == null || motif.isBlank() ? null : motif.strip());
        depot.save(ligne);
    }

    /** Triée : l'ordre d'un ensemble relu en base varie, et n'est pas une modification. */
    private static String liste(Collection<?> valeurs) {
        return valeurs.isEmpty() ? null : valeurs.stream().map(String::valueOf).sorted().collect(Collectors.joining(", "));
    }

    private static String texte(Object valeur) {
        return valeur == null || valeur.toString().isBlank() ? null : valeur.toString();
    }
}
