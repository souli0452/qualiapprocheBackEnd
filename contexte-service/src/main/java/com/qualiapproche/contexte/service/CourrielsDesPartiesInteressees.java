package com.qualiapproche.contexte.service;

import com.qualiapproche.common.messagerie.Courriels;
import com.qualiapproche.common.messagerie.courriel.EmailHighlight;
import com.qualiapproche.common.messagerie.courriel.EmailMetaItem;
import com.qualiapproche.common.messagerie.courriel.EmailTemplatePayload;
import com.qualiapproche.common.messagerie.courriel.EmailTone;
import com.qualiapproche.contexte.entities.ExigencePI;
import com.qualiapproche.contexte.entities.PartieInteressee;
import com.qualiapproche.contexte.enumeration.StatutPI;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

/**
 * Ce que le registre des parties intéressées écrit à ses responsables.
 *
 * <p>Déposé dans la boîte d'envoi du service, dans la transaction du geste qui le motive : un geste
 * annulé n'annonce rien.</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CourrielsDesPartiesInteressees {

    private static final String MODULE = "Parties Intéressées";
    private static final String RAISON = "Vous recevez ce message en tant que responsable de cette partie intéressée.";
    private static final DateTimeFormatter JOUR = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final Courriels courriels;
    private final Organisme organisme;

    public void annoncerLeStatut(PartieInteressee pi, StatutPI statut) {
        switch (statut) {
            case EN_ANALYSE -> envoyer(pi, "Partie intéressée à analyser — ", "piSoumiseAnalyse",
                    EmailTemplatePayload.builder().tone(EmailTone.INFO)
                            .kicker("Nouvelle partie intéressée")
                            .title("Une partie intéressée vous est confiée pour analyse")
                            .paragraphs(List.of(
                                    "Une partie intéressée vient d'être soumise à votre analyse dans le registre PIP.",
                                    "Évaluez sa pertinence en appliquant les critères configurés pour votre organisation.")));
            case PERTINENTE, NON_PERTINENTE, A_REEXAMINER -> envoyer(pi, "PI validée — ", "piEvaluationAValider",
                    EmailTemplatePayload.builder().tone(EmailTone.SUCCESS)
                            .kicker("Évaluation validée")
                            .title("L'évaluation de pertinence a été validée")
                            .paragraphs(List.of("La cotation de pertinence de la partie intéressée a été validée."))
                            .metadata(List.of(new EmailMetaItem("Pertinence",
                                    pi.getPertinence() == null ? "Indéterminée" : pi.getPertinence().libelle()))));
            case REJETEE -> envoyer(pi, "PI rejetée — ", "piRejeteePourInfo",
                    EmailTemplatePayload.builder().tone(EmailTone.DANGER)
                            .kicker("Dossier rejeté")
                            .title("La partie intéressée a été rejetée")
                            .paragraphs(List.of("Le dossier de cette partie intéressée a été rejeté."))
                            .metadata(pi.getMotifRejet() == null ? List.of()
                                    : List.of(new EmailMetaItem("Motif", pi.getMotifRejet()))));
            default -> log.debug("PI {} : le statut {} ne s'annonce pas.", pi.getReference(), statut);
        }
    }

    public void rappelerLaRevue(PartieInteressee pi) {
        LocalDate prevue = pi.getDateProchainerRevue();
        envoyer(pi, "Revue PI à programmer — ", "piRevueADeclencher",
                EmailTemplatePayload.builder().tone(EmailTone.WARNING)
                        .kicker("Revue périodique")
                        .title("Une revue de partie intéressée est à programmer")
                        .paragraphs(List.of("La date de revue de cette partie intéressée est proche. "
                                + "Planifiez la revue afin de maintenir l'évaluation à jour."))
                        .metadata(prevue == null ? List.of()
                                : List.of(new EmailMetaItem("Date prévue", prevue.format(JOUR)))));
    }

    public void rappelerLEcheance(ExigencePI exigence) {
        LocalDate echeance = exigence.getDateEcheance() != null ? exigence.getDateEcheance() : exigence.getDateApplication();
        long restants = echeance == null ? 0 : ChronoUnit.DAYS.between(LocalDate.now(), echeance);
        boolean retard = restants < 0;
        long jours = Math.abs(restants);
        envoyer(exigence.getResponsableExigenceId(), exigence.getReference(), exigence.getLibelle(),
                "Exigence PI à traiter — ", "piExigenceEcheance",
                EmailTemplatePayload.builder().tone(retard ? EmailTone.DANGER : EmailTone.WARNING)
                        .kicker("Exigence — Échéance")
                        .title(retard ? "Une exigence est en retard de traitement" : "Une exigence approche de son échéance")
                        .paragraphs(List.of("L'exigence « " + exigence.getLibelle() + " » de "
                                + exigence.getPartieInteresseeDenomination() + " nécessite une action."))
                        .metadata(exigence.getDateEcheance() == null ? List.of()
                                : List.of(new EmailMetaItem("Échéance", exigence.getDateEcheance().format(JOUR)),
                                        new EmailMetaItem(retard ? "Retard" : "Délai restant",
                                                jours + " jour" + (jours > 1 ? "s" : ""))))
                        .reason("Vous recevez ce message car cette exigence relève de votre organisation."));
    }

    private void envoyer(PartieInteressee pi, String objet, String modele,
                         EmailTemplatePayload.EmailTemplatePayloadBuilder contenu) {
        envoyer(pi.getResponsableId(), pi.getReference(), pi.getDenomination(), objet, modele, contenu.reason(RAISON));
    }

    private void envoyer(UUID responsable, String reference, String intitule, String objet, String modele,
                         EmailTemplatePayload.EmailTemplatePayloadBuilder contenu) {
        String adresse = responsable == null ? null : organisme.courrielOuRien(responsable.toString());
        if (adresse == null) {
            log.warn("{} : responsable {} sans courriel, « {} » non envoyé.", reference, responsable, modele);
            return;
        }
        courriels.envoyerGabarit(adresse, null, objet + reference,
                contenu.module(MODULE).recipientName(organisme.nomOuRien(responsable.toString()))
                        .highlight(EmailHighlight.reference("Référence", reference, intitule)).build(), modele);
    }
}
