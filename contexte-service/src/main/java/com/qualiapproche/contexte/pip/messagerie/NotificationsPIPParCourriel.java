package com.qualiapproche.contexte.pip.messagerie;

import com.qualiapproche.common.messagerie.Courriels;
import com.qualiapproche.common.messagerie.courriel.EmailCta;
import com.qualiapproche.common.messagerie.courriel.EmailHighlight;
import com.qualiapproche.common.messagerie.courriel.EmailMetaItem;
import com.qualiapproche.common.messagerie.courriel.EmailTemplatePayload;
import com.qualiapproche.common.messagerie.courriel.EmailTone;
import com.qualiapproche.contexte.pip.client.UserPIPClient;
import com.qualiapproche.contexte.pip.entities.ExigencePI;
import com.qualiapproche.contexte.pip.entities.PartieInteressee;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationsPIPParCourriel {

    static final String MODULE = "Parties Intéressées";
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final Courriels courriels;
    private final UserPIPClient userClient;

    public void notifierSoumission(PartieInteressee pi, String lien) {
        String email = resolveEmail(pi.getResponsableId());
        if (email == null) {
            log.warn("PI {} : responsable {} sans courriel, notification soumission ignorée.",
                    pi.getReference(), pi.getResponsableId());
            return;
        }
        String nom = resolveName(pi.getResponsableId());
        EmailTemplatePayload contenu = EmailTemplatePayload.builder()
                .module(MODULE)
                .tone(EmailTone.INFO)
                .kicker("Nouvelle partie intéressée")
                .title("Une partie intéressée vous est confiée pour analyse")
                .recipientName(nom)
                .paragraphs(List.of(
                        "Une partie intéressée vient d'être soumise à votre analyse dans le registre PIP.",
                        "Évaluez sa pertinence en appliquant les critères configurés pour votre organisation."))
                .highlight(EmailHighlight.reference("Référence", pi.getReference(), pi.getDenomination()))
                .cta(lien == null ? null : new EmailCta("Analyser la PI", lien))
                .reason("Vous recevez ce message en tant que responsable désigné de cette partie intéressée.")
                .build();
        courriels.envoyerGabarit(email, null,
                "Partie intéressée à analyser — " + pi.getReference(), contenu, "piSoumiseAnalyse");
    }

    public void notifierValidation(PartieInteressee pi, String lien) {
        String email = resolveEmail(pi.getResponsableId());
        if (email == null) {
            return;
        }
        String nom = resolveName(pi.getResponsableId());
        String pertinenceLib = pi.getPertinence() != null ? pi.getPertinence().libelle() : "Indéterminée";
        EmailTemplatePayload contenu = EmailTemplatePayload.builder()
                .module(MODULE)
                .tone(EmailTone.SUCCESS)
                .kicker("Évaluation validée")
                .title("L'évaluation de pertinence a été validée")
                .recipientName(nom)
                .paragraphs(List.of("La cotation de pertinence de la partie intéressée a été validée."))
                .highlight(EmailHighlight.reference("Référence", pi.getReference(), pi.getDenomination()))
                .metadata(List.of(new EmailMetaItem("Pertinence", pertinenceLib)))
                .cta(lien == null ? null : new EmailCta("Voir la fiche PI", lien))
                .reason("Vous recevez ce message en tant que responsable de cette partie intéressée.")
                .build();
        courriels.envoyerGabarit(email, null,
                "PI validée — " + pi.getReference(), contenu, "piEvaluationAValider");
    }

    public void notifierRejet(PartieInteressee pi, String motif, String lien) {
        String email = resolveEmail(pi.getResponsableId());
        if (email == null) {
            return;
        }
        String nom = resolveName(pi.getResponsableId());
        EmailTemplatePayload contenu = EmailTemplatePayload.builder()
                .module(MODULE)
                .tone(EmailTone.DANGER)
                .kicker("Dossier rejeté")
                .title("La partie intéressée a été rejetée")
                .recipientName(nom)
                .paragraphs(List.of("Le dossier de cette partie intéressée a été rejeté."))
                .highlight(EmailHighlight.reference("Référence", pi.getReference(), pi.getDenomination()))
                .metadata(motif == null ? List.of() :
                        List.of(new EmailMetaItem("Motif", motif)))
                .cta(lien == null ? null : new EmailCta("Consulter le dossier", lien))
                .reason("Vous recevez ce message en tant que responsable de cette partie intéressée.")
                .build();
        courriels.envoyerGabarit(email, null,
                "PI rejetée — " + pi.getReference(), contenu, "piRejeteePourInfo");
    }

    public void notifierEcheanceExigence(ExigencePI exi, long joursRestants, String lien) {
        String email = resolveEmail(exi.getResponsableExigenceId());
        if (email == null) {
            log.warn("Exigence {} : responsable {} sans courriel, notification échéance ignorée.",
                    exi.getReference(), exi.getResponsableExigenceId());
            return;
        }
        boolean retard = joursRestants < 0;
        EmailTone tone = retard ? EmailTone.DANGER : EmailTone.WARNING;
        String titre = retard
                ? "Une exigence est en retard de traitement"
                : "Une exigence approche de son échéance";
        List<EmailMetaItem> meta = exi.getDateEcheance() != null
                ? List.of(new EmailMetaItem("Échéance", exi.getDateEcheance().format(DATE)),
                          new EmailMetaItem(retard ? "Retard" : "Délai restant",
                                  Math.abs(joursRestants) + " jour" + (Math.abs(joursRestants) > 1 ? "s" : "")))
                : List.of();
        EmailTemplatePayload contenu = EmailTemplatePayload.builder()
                .module(MODULE)
                .tone(tone)
                .kicker("Exigence — Échéance")
                .title(titre)
                .paragraphs(List.of(
                        "L'exigence « " + exi.getLibelle() + " » de " + exi.getPartieInteresseeDenomination()
                                + " nécessite une action."))
                .highlight(EmailHighlight.reference("Référence", exi.getReference(), exi.getLibelle()))
                .metadata(meta)
                .cta(lien == null ? null : new EmailCta("Ouvrir l'exigence", lien))
                .reason("Vous recevez ce message car cette exigence relève de votre organisation.")
                .build();
        courriels.envoyerGabarit(email, null,
                "Exigence PI à traiter — " + exi.getReference(), contenu, "piExigenceEcheance");
    }

    public void notifierRevue(PartieInteressee pi, LocalDate dateRevue, String lien) {
        String email = resolveEmail(pi.getResponsableId());
        if (email == null) {
            log.warn("PI {} : responsable {} sans courriel, notification revue ignorée.",
                    pi.getReference(), pi.getResponsableId());
            return;
        }
        String nom = resolveName(pi.getResponsableId());
        EmailTemplatePayload contenu = EmailTemplatePayload.builder()
                .module(MODULE)
                .tone(EmailTone.WARNING)
                .kicker("Revue périodique")
                .title("Une revue de partie intéressée est à programmer")
                .recipientName(nom)
                .paragraphs(List.of(
                        "La date de revue de cette partie intéressée est proche. "
                                + "Planifiez la revue afin de maintenir l'évaluation à jour."))
                .highlight(EmailHighlight.reference("Référence", pi.getReference(), pi.getDenomination()))
                .metadata(dateRevue != null
                        ? List.of(new EmailMetaItem("Date prévue", dateRevue.format(DATE)))
                        : List.of())
                .cta(lien == null ? null : new EmailCta("Lancer la revue", lien))
                .reason("Vous recevez ce message en tant que responsable de cette partie intéressée.")
                .build();
        courriels.envoyerGabarit(email, null,
                "Revue PI à programmer — " + pi.getReference(), contenu, "piRevueADeclencher");
    }

    private String resolveEmail(UUID userId) {
        if (userId == null) {
            return null;
        }
        try {
            Map<String, Object> user = userClient.getUserById(userId.toString());
            Object email = user.get("email");
            return email instanceof String s && !s.isBlank() ? s.trim() : null;
        } catch (Exception e) {
            log.warn("Impossible de résoudre le courriel de l'utilisateur {} : {}", userId, e.getMessage());
            return null;
        }
    }

    private String resolveName(UUID userId) {
        if (userId == null) {
            return null;
        }
        try {
            Map<String, Object> user = userClient.getUserById(userId.toString());
            Object prenom = user.get("firstName");
            Object nom = user.get("lastName");
            String full = ((prenom != null ? prenom.toString() : "") + " "
                    + (nom != null ? nom.toString() : "")).trim();
            return full.isBlank() ? null : full;
        } catch (Exception e) {
            return null;
        }
    }
}
