package com.qualiapproche.amelioration.messagerie;

import com.qualiapproche.amelioration.entities.PlanAction;
import com.qualiapproche.amelioration.utils.ReglagesOrganisation;
import com.qualiapproche.common.messagerie.Courriels;
import com.qualiapproche.common.messagerie.courriel.EmailCta;
import com.qualiapproche.common.messagerie.courriel.EmailHighlight;
import com.qualiapproche.common.messagerie.courriel.EmailMetaItem;
import com.qualiapproche.common.messagerie.courriel.EmailTemplatePayload;
import com.qualiapproche.common.messagerie.courriel.EmailTone;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

import static com.qualiapproche.common.utils.ClesReglages.RESPONSABLE_QUALITE_EMAIL;

/**
 * Les courriels de relance d'un plan d'action dont l'échéance approche, tombe aujourd'hui ou est
 * dépassée, mis en page dans le gabarit maître QualiSira.
 *
 * <p>Ils reprennent le texte des gabarits {@code alertePlanAction}, {@code alerteLastDay} et
 * {@code alerteEpuise}, et le responsable qualité reste en copie : c'est lui qui suit les retards.</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RappelsDEcheanceParCourriel {

    static final String MODULE = "Plan d'action";
    static final String MOTIF = "Vous recevez ce message en tant que responsable de ce plan d'action.";
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final Courriels courriels;
    private final ReglagesOrganisation reglagesOrganisation;

    /**
     * Dépose la relance qui correspond au délai restant.
     *
     * @param joursRestants jours jusqu'à l'échéance : positif à venir, zéro aujourd'hui, négatif dépassée
     */
    public void envoyer(PlanAction action, long joursRestants, String sujet, String lien) {
        courriels.envoyerGabarit(action.getResponsableEmail(), courrielDuResponsableQualite(), sujet,
                contenu(action, joursRestants, lien), origine(joursRestants));
    }

    /** Même nom que les anciens gabarits : la trace d'envoi reste lisible d'une version à l'autre. */
    static String origine(long joursRestants) {
        return joursRestants >= 1 ? "alertePlanAction" : joursRestants == 0 ? "alerteLastDay" : "alerteEpuise";
    }

    static EmailTemplatePayload contenu(PlanAction action, long joursRestants, String lien) {
        String reference = vide(action.getNumeroNc());
        List<EmailMetaItem> lignes = new ArrayList<>();
        if (vide(action.getNumeroOdre()) != null) {
            lignes.add(new EmailMetaItem("Plan d'action", "N° " + action.getNumeroOdre().strip()));
        }
        if (action.getDateEcheance() != null) {
            lignes.add(new EmailMetaItem("Échéance", action.getDateEcheance().format(DATE)));
        }

        EmailTemplatePayload.EmailTemplatePayloadBuilder courriel = EmailTemplatePayload.builder()
                .module(MODULE)
                .code(reference)
                .recipientName(vide(action.getResponsableNomComplet()))
                .cta(vide(lien) == null ? null : new EmailCta(null, lien))
                .reason(MOTIF);

        if (joursRestants >= 1) {
            lignes.add(new EmailMetaItem("Délai restant", joursRestants + " jour" + (joursRestants > 1 ? "s" : "")));
            courriel.tone(EmailTone.WARNING)
                    .kicker("Échéance à venir")
                    .title("Votre plan d'action approche de son échéance")
                    .paragraphs(List.of("Un plan d'action placé sous votre responsabilité est en attente de traitement "
                            + "et approche de sa date d'échéance."))
                    .highlight(reference == null ? null : EmailHighlight.reference("Référence", reference, null))
                    .recommendedAction("Engagez l'exécution et enregistrez vos traitements avant l'échéance.");
            return avecBouton(courriel, lignes, lien, "Ouvrir le plan d'action");
        }
        if (joursRestants == 0) {
            courriel.tone(EmailTone.WARNING)
                    .kicker("Dernier jour")
                    .title("Votre plan d'action arrive à échéance aujourd'hui")
                    .paragraphs(List.of(
                            "Le plan d'action associé à " + laNc(reference) + " arrive à échéance aujourd'hui.",
                            "C'est le dernier jour pour finaliser et soumettre les actions correctives planifiées. "
                                    + "Passé ce délai, le dossier sera signalé en retard."))
                    .highlight(reference == null ? null : EmailHighlight.reference("Référence du dossier", reference, null));
            return avecBouton(courriel, lignes, lien, "Soumettre mes réalisations");
        }
        long retard = -joursRestants;
        lignes.add(new EmailMetaItem("Retard", retard + " jour" + (retard > 1 ? "s" : "")));
        courriel.tone(EmailTone.DANGER)
                .kicker("Échéance dépassée")
                .title("Le délai de traitement est dépassé")
                .paragraphs(List.of(
                        "Le délai imparti au traitement du plan d'action associé à " + laNc(reference) + " est dépassé. "
                                + "Aucune action corrective n'a été enregistrée avant l'échéance.",
                        "Le dossier est désormais signalé en retard dans le suivi qualité. Une régularisation est "
                                + "attendue sans délai."))
                .highlight(reference == null ? null : EmailHighlight.callout("Référence du dossier", reference,
                        "Échéance dépassée de " + retard + " jour" + (retard > 1 ? "s" : "") + "."));
        return avecBouton(courriel, lignes, lien, "Régulariser le dossier");
    }

    private static EmailTemplatePayload avecBouton(EmailTemplatePayload.EmailTemplatePayloadBuilder courriel,
                                                   List<EmailMetaItem> lignes, String lien, String libelle) {
        return courriel.metadata(lignes)
                .cta(vide(lien) == null ? null : new EmailCta(libelle, lien))
                .build();
    }

    private static String laNc(String reference) {
        return reference == null ? "la non-conformité" : "la non-conformité " + reference;
    }

    private static String vide(String valeur) {
        return valeur == null || valeur.isBlank() ? null : valeur.strip();
    }

    /**
     * Courriel du responsable qualité, mis en copie, ou {@code null} : une copie manquante ne doit
     * pas empêcher le responsable du plan d'être relancé.
     */
    private String courrielDuResponsableQualite() {
        String courriel = reglagesOrganisation.valeur(RESPONSABLE_QUALITE_EMAIL);
        if (courriel == null) {
            log.warn("Le responsable qualité doit être en copie des relances d'échéance, mais le réglage « {} » "
                    + "n'est pas renseigné : la relance part sans copie.", RESPONSABLE_QUALITE_EMAIL);
        }
        return courriel;
    }
}
