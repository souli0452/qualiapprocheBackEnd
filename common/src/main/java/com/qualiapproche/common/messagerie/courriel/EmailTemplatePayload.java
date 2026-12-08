package com.qualiapproche.common.messagerie.courriel;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Builder;

import java.util.List;
import java.util.Objects;

/**
 * Le contenu d'un courriel, sans sa mise en page : ce qu'un service dépose quand il laisse
 * workflow-service rendre le gabarit maître QualiSira.
 *
 * <p>Tous les courriels partagent ainsi le même en-tête, la même hiérarchie (récapitulatif avant
 * le bouton) et le même pied de page ; un service ne décrit que ce qui lui est propre.</p>
 *
 * @param tone              sévérité, qui fixe les couleurs ; {@link EmailTone#INFO} si absente
 * @param module            badge de l'en-tête (« Pilotage », « Non-Conformité »…)
 * @param kicker            catégorie, en pilule au-dessus du titre
 * @param code              code accolé à la catégorie (« AL-06 »), facultatif
 * @param title             titre principal, sur une ligne
 * @param preheader         aperçu dans la boîte de réception, facultatif
 * @param recipientName     nom pour la salutation ; sans lui, pas de salutation
 * @param paragraphs        un ou deux paragraphes courts
 * @param highlight         encadré principal, facultatif
 * @param metadata          lignes clé / valeur, facultatives
 * @param recommendedAction action proposée, facultative
 * @param cta               bouton d'action unique, facultatif
 * @param fallbackUrl       lien texte copiable sous le bouton (activation, réinitialisation)
 * @param reason            motif d'envoi, en pied de page (« Vous recevez ce message en tant que… »)
 */
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public record EmailTemplatePayload(
        EmailTone tone,
        String module,
        String kicker,
        String code,
        String title,
        String preheader,
        String recipientName,
        List<String> paragraphs,
        EmailHighlight highlight,
        List<EmailMetaItem> metadata,
        String recommendedAction,
        EmailCta cta,
        String fallbackUrl,
        String reason) {

    /**
     * Version du contrat. À incrémenter quand un champ change de sens : le consommateur la
     * journalise s'il reçoit une version plus récente que la sienne.
     */
    public static final int VERSION = 1;

    public EmailTemplatePayload {
        if (tone == null) {
            tone = EmailTone.INFO;
        }
        paragraphs = paragraphs == null ? List.of() : paragraphs.stream().filter(Objects::nonNull).toList();
        metadata = metadata == null ? List.of() : metadata.stream().filter(Objects::nonNull).toList();
    }

    /** Vrai si le contenu porte un secret : il doit alors partir en courriel confidentiel. */
    public boolean porteUnSecret() {
        return highlight != null && highlight.type() == EmailHighlight.Type.SECRET;
    }
}
