package com.qualiapproche.evaluation.service;

import com.qualiapproche.common.messagerie.courriel.EmailCta;
import com.qualiapproche.common.messagerie.courriel.EmailHighlight;
import com.qualiapproche.common.messagerie.courriel.EmailMetaItem;
import com.qualiapproche.common.messagerie.courriel.EmailTemplatePayload;
import com.qualiapproche.common.messagerie.courriel.EmailTone;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Le contenu des courriels du module Audit, à mettre en page dans le gabarit maître QualiSira :
 * annonce d'un audit validé ou d'un plan partagé, rappel avant démarrage, relance de signature et
 * publication des constats.
 *
 * <p>Le texte reprend celui des anciens gabarits {@code courriel/annonceAudit},
 * {@code rappelEcheance}, {@code relanceSignature} et {@code constatsPublies}.</p>
 */
final class CourrielsDAudit {

    static final String MODULE = "Audit";

    private CourrielsDAudit() {
    }

    /** L'audit validé (à l'équipe et aux pilotes), ou son plan partagé (aux pilotes). */
    static EmailTemplatePayload annonce(AnnoncesDeLAudit.Geste geste, String nomComplet, String titre, String reference,
                                        String processus, String debut, String fin, String referencePlan, String lien) {
        boolean validation = geste == AnnoncesDeLAudit.Geste.VALIDATION;
        String paragraphe = validation
                ? "L'audit " + reference + " du processus " + processus + " est validé"
                        + (debut == null ? "" : ", prévu " + periode(debut, fin)) + "."
                : "Le plan de l'audit " + reference + " du processus " + processus + " vous est partagé"
                        + (debut == null ? "" : " : l'audit se tiendra " + periode(debut, fin)) + ".";
        List<EmailMetaItem> lignes = new ArrayList<>();
        ajouter(lignes, "Processus", processus);
        ajouter(lignes, "Période", debut == null ? null : periode(debut, fin));
        ajouter(lignes, "Votre rôle", titre);
        if (!validation) {
            ajouter(lignes, "Plan d'audit", referencePlan);
        }
        return EmailTemplatePayload.builder()
                .tone(EmailTone.INFO)
                .module(MODULE)
                .kicker(validation ? "Audit validé" : "Plan d'audit partagé")
                .code(reference)
                .title(validation ? "Un audit de votre périmètre est validé" : "Le plan d'un audit vous est partagé")
                .preheader(paragraphe)
                .recipientName(nomComplet)
                .paragraphs(List.of(paragraphe))
                .highlight(reference == null ? null : EmailHighlight.reference("Audit", reference, null))
                .metadata(lignes)
                .cta(bouton("Consulter l'audit", lien))
                .reason(motif(titre))
                .build();
    }

    /** Le rappel d'une règle de notification, quelques jours avant le démarrage de l'audit. */
    static EmailTemplatePayload rappel(String nomComplet, String titre, String regle, String reference,
                                       String processus, String debut, String fin, int delaiJours, String lien) {
        String delai = delaiJours + (delaiJours > 1 ? " jours" : " jour");
        List<EmailMetaItem> lignes = new ArrayList<>();
        ajouter(lignes, "Processus", processus);
        ajouter(lignes, "Période", debut == null ? null : periode(debut, fin));
        ajouter(lignes, "Règle de rappel", regle);
        return EmailTemplatePayload.builder()
                .tone(EmailTone.INFO)
                .module(MODULE)
                .kicker("Rappel d'échéance")
                .code(reference)
                .title("Un audit démarre dans " + delai)
                .preheader("L'audit " + reference + " du processus " + processus + " démarre dans " + delai + ".")
                .recipientName(nomComplet)
                .paragraphs(List.of("L'audit " + reference + " du processus " + processus + " démarre dans " + delai
                        + (debut == null ? "" : ", le " + debut + (fin == null ? "" : " (jusqu'au " + fin + ")")) + "."))
                .highlight(EmailHighlight.callout("Démarrage", "Dans " + delai, debut == null ? null : "Le " + debut + "."))
                .metadata(lignes)
                .cta(bouton("Consulter l'audit", lien))
                .reason(motif(titre))
                .build();
    }

    /** La relance d'un signataire dont le visa retient le rapport. */
    static EmailTemplatePayload relanceDeSignature(String nomComplet, String reference, String referenceRapport,
                                                   String role, String relancePar, String lien) {
        List<String> paragraphes = new ArrayList<>();
        paragraphes.add("Le rapport de l'audit " + reference + (referenceRapport == null ? "" : " (" + referenceRapport + ")")
                + " attend votre visa" + (role == null ? "" : " — " + role) + ".");
        if (relancePar != null) {
            paragraphes.add("Relance de " + relancePar + ".");
        }
        List<EmailMetaItem> lignes = new ArrayList<>();
        ajouter(lignes, "Audit", reference);
        ajouter(lignes, "Visa attendu", role);
        ajouter(lignes, "Relance de", relancePar);
        return EmailTemplatePayload.builder()
                .tone(EmailTone.WARNING)
                .module(MODULE)
                .kicker("Signature attendue")
                .code(reference)
                .title("Un rapport d'audit attend votre signature")
                .preheader("Le rapport de l'audit " + reference + " attend votre visa.")
                .recipientName(nomComplet)
                .paragraphs(paragraphes)
                .highlight(EmailHighlight.reference("Rapport", referenceRapport != null ? referenceRapport : reference, null))
                .metadata(lignes)
                .cta(bouton("Ouvrir le rapport", lien))
                .reason("Vous recevez ce message en tant que signataire du rapport d'audit.")
                .build();
    }

    /**
     * La publication des constats, au pilote du processus audité. Chaque constat devient une ligne
     * du récapitulatif : sa nature, puis son point de contrôle et son observation.
     */
    static EmailTemplatePayload constatsPublies(String nomComplet, String reference, String processus,
                                                List<Map<String, Object>> constats, long ecarts, String lien) {
        int nombre = constats.size();
        String combien = nombre + (nombre > 1 ? " constats" : " constat");
        List<String> paragraphes = new ArrayList<>();
        paragraphes.add("L'équipe d'audit a validé " + combien + " de l'audit " + reference
                + " portant sur votre processus " + processus + ".");
        if (ecarts > 0) {
            paragraphes.add("Écarts parmi eux : " + ecarts + ". Ils sont transmis au module Non-conformités, où leur "
                    + "traitement vous sera soumis.");
        }
        List<EmailMetaItem> lignes = new ArrayList<>();
        for (Map<String, Object> c : constats) {
            String nature = texte(c.get("nature"), "—") + (Boolean.TRUE.equals(c.get("ecart")) ? " (écart)" : "");
            String point = texte(c.get("point"), null);
            String observation = texte(c.get("observation"), null);
            String valeur = point == null ? observation : observation == null ? point : point + " — " + observation;
            lignes.add(new EmailMetaItem(nature, valeur == null ? "—" : valeur));
        }
        return EmailTemplatePayload.builder()
                .tone(ecarts > 0 ? EmailTone.WARNING : EmailTone.INFO)
                .module(MODULE)
                .kicker("Constats publiés")
                .code(reference)
                .title("Les constats d'un audit de votre processus sont publiés")
                .preheader("Audit " + reference + " — " + combien + (nombre > 1 ? " publiés" : " publié"))
                .recipientName(nomComplet)
                .paragraphs(paragraphes)
                .highlight(EmailHighlight.callout("Constats publiés", combien,
                        ecarts > 0 ? "Dont " + ecarts + (ecarts > 1 ? " écarts" : " écart") + " à traiter." : "Aucun écart."))
                .metadata(lignes)
                .cta(bouton("Consulter l'audit", lien))
                .reason("Vous recevez ce message en tant que pilote du processus audité.")
                .build();
    }

    /** Une information simple, avec ses lignes de détail : programme modifié, rapport diffusé. */
    static EmailTemplatePayload information(String nomComplet, String titreDuLecteur, String titre, String paragraphe,
                                            java.util.Map<String, String> details, String lien) {
        List<EmailMetaItem> lignes = new ArrayList<>();
        details.forEach((libelle, valeur) -> ajouter(lignes, libelle, valeur));
        return EmailTemplatePayload.builder()
                .tone(EmailTone.INFO)
                .module(MODULE)
                .kicker("Information")
                .title(titre)
                .preheader(paragraphe)
                .recipientName(nomComplet == null ? "Madame, Monsieur" : nomComplet)
                .paragraphs(List.of(paragraphe))
                .metadata(lignes)
                .cta(bouton("Consulter l'audit", lien))
                .reason(motif(titreDuLecteur))
                .build();
    }

    /** Les variables d'un dossier pour les courriels du circuit : nom, valeur, nom, valeur... Une valeur absente est omise. */
    static java.util.Map<String, String> description(String... nomsEtValeurs) {
        java.util.Map<String, String> valeurs = new java.util.LinkedHashMap<>();
        for (int i = 0; i < nomsEtValeurs.length; i += 2) {
            if (nomsEtValeurs[i + 1] != null) {
                valeurs.put(nomsEtValeurs[i], nomsEtValeurs[i + 1]);
            }
        }
        return valeurs;
    }

    private static String periode(String debut, String fin) {
        return fin == null ? "le " + debut : "du " + debut + " au " + fin;
    }

    private static String motif(String titre) {
        return titre == null ? null : "Vous recevez ce message en tant que : " + titre + ".";
    }

    private static EmailCta bouton(String libelle, String lien) {
        return lien == null || lien.isBlank() ? null : new EmailCta(libelle, lien);
    }

    private static void ajouter(List<EmailMetaItem> lignes, String libelle, String valeur) {
        if (valeur != null && !valeur.isBlank()) {
            lignes.add(new EmailMetaItem(libelle, valeur));
        }
    }

    private static String texte(Object valeur, String defaut) {
        return valeur == null || valeur.toString().isBlank() ? defaut : valeur.toString().strip();
    }
}
