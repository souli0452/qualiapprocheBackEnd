package com.qualiapproche.common.messagerie.courriel;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * L'encadré principal du récapitulatif : le détail d'une alerte, une référence de dossier, ou un
 * secret (mot de passe temporaire).
 *
 * @param type  la forme de l'encadré
 * @param label son intitulé (« Détail de l'alerte », « Référence »…)
 * @param value ce qu'il met en exergue
 * @param hint  une précision facultative
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record EmailHighlight(Type type, String label, String value, String hint) {

    public enum Type {
        /** Encadré coloré selon le ton : alerte, retard. */
        CALLOUT,
        /** Valeur en chasse fixe : référence d'un dossier. */
        REFERENCE,
        /** Valeur en chasse fixe : un secret. Le courriel doit partir en confidentiel. */
        SECRET
    }

    public EmailHighlight {
        if (type == null) {
            type = Type.CALLOUT;
        }
    }

    public static EmailHighlight callout(String label, String value, String hint) {
        return new EmailHighlight(Type.CALLOUT, label, value, hint);
    }

    public static EmailHighlight reference(String label, String value, String hint) {
        return new EmailHighlight(Type.REFERENCE, label, value, hint);
    }

    public static EmailHighlight secret(String label, String value, String hint) {
        return new EmailHighlight(Type.SECRET, label, value, hint);
    }
}
