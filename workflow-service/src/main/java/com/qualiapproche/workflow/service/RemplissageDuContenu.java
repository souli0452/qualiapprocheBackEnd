package com.qualiapproche.workflow.service;

import com.qualiapproche.common.messagerie.courriel.ContenuDeCourriel;
import com.qualiapproche.common.messagerie.courriel.EmailCta;
import com.qualiapproche.common.messagerie.courriel.EmailHighlight;
import com.qualiapproche.common.messagerie.courriel.EmailMetaItem;
import com.qualiapproche.common.messagerie.courriel.EmailTemplatePayload;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Remplit le contenu d'un modèle avec les variables d'un courriel : ce qui part dans le gabarit
 * maître QualiSira.
 *
 * <p><b>Variables</b> : {@code {nom}} est remplacé par sa valeur ; une variable inconnue ({@code {numeroNC}})
 * reste telle quelle, pour qu'une faute de frappe se voie dans l'aperçu plutôt que de
 * s'effacer en silence. <b>Passages facultatifs</b> : {@code [ par {auteur}]} est retiré en entier si
 * l'une de ses variables est vide ou absente ; sinon, seuls les crochets disparaissent. Des crochets
 * sans variable restent du texte.</p>
 *
 * <p>Les valeurs restent du texte : le gabarit maître les échappe. Un paragraphe, une ligne ou un
 * encadré vides après remplissage sont omis.</p>
 */
public final class RemplissageDuContenu {

    /** Les variables qu'un courriel d'étape fournit ; vides si l'envoi n'en a pas la valeur. */
    public static final java.util.Set<String> VARIABLES = java.util.Set.of(
            "fullName", "numeroNc", "reference", "auteur", "observation", "etape", "dateEcheance", "link",
            // Décrites par le module qui détient le dossier (risques et opportunités).
            "intitule", "processus", "categorie", "niveauCriticite", "criticiteActuelle", "criticiteCible",
            "optionTraitement", "createur", "responsable", "pilote", "porteur", "joursRestants",
            "dateProchaineRevue", "dateReexamen", "motifAbandon", "beneficeAttendu", "priorite",
            "referenceNc", "typeRemontee", "suite",
            // Propres aux enjeux.
            "typeEnjeu", "pertinence", "justification", "motifArbitrage", "strategie", "objectif",
            "resultatEfficacite", "nombreActions",
            // Propres aux actions de traitement : l'échéance de l'action, distincte de celle de l'étape.
            "origine", "echeanceAction", "critereEfficacite", "constatEfficacite", "justificationCloture",
            // Les rubriques du récapitulatif des enjeux : celle qui est vide ne s'affiche pas.
            "aEvaluer", "aReexaminer", "plansAEvaluer", "revuesProches", "actionsEnRetard", "actionsProches",
            "actionsAReattribuer", "aValider",
            // Propres au module Audit.
            "motif", "changements", "audits", "nombreAudits");

    private static final Pattern VARIABLE = Pattern.compile("\\{([A-Za-z][A-Za-z0-9_]*)\\}");
    private static final Pattern FACULTATIF = Pattern.compile("\\[([^\\[\\]]*\\{[A-Za-z][A-Za-z0-9_]*\\}[^\\[\\]]*)\\]");

    private RemplissageDuContenu() {
    }

    public static EmailTemplatePayload remplir(ContenuDeCourriel c, Map<String, String> variables) {
        Map<String, String> v = variables == null ? Map.of() : variables;
        String reference = premier(v.get("numeroNc"), v.get("reference"));
        String lien = valeur(v, "link");
        String titre = texte(c.titre(), v);

        List<String> paragraphes = new ArrayList<>();
        for (String p : c.paragraphes()) {
            String rempli = texte(p, v);
            if (!rempli.isEmpty()) {
                paragraphes.add(rempli);
            }
        }
        List<EmailMetaItem> lignes = new ArrayList<>();
        for (ContenuDeCourriel.Ligne l : c.lignes()) {
            String libelle = texte(l.libelle(), v);
            String valeur = texte(l.valeur(), v);
            if (!libelle.isEmpty() && !valeur.isEmpty()) {
                lignes.add(new EmailMetaItem(libelle, valeur));
            }
        }
        EmailHighlight encadre = null;
        if (c.encadre() != null) {
            String valeur = texte(c.encadre().valeur(), v);
            if (!valeur.isEmpty()) {
                encadre = new EmailHighlight(c.encadre().type() == EmailHighlight.Type.SECRET
                        ? EmailHighlight.Type.REFERENCE : c.encadre().type(),
                        vide(texte(c.encadre().libelle(), v)), valeur, vide(texte(c.encadre().precision(), v)));
            }
        }
        String bouton = texte(c.libelleBouton(), v);
        return EmailTemplatePayload.builder()
                .tone(c.ton())
                .module(vide(texte(c.module(), v)))
                .kicker(vide(texte(c.kicker(), v)))
                .code(reference)
                .title(titre.isEmpty() ? "Notification QualiSira" : titre)
                .preheader(titre.isEmpty() ? null : titre + (reference == null ? "" : " — " + reference))
                .recipientName(premier(v.get("fullName"), null))
                .paragraphs(paragraphes)
                .highlight(encadre)
                .metadata(lignes)
                .recommendedAction(vide(texte(c.actionProposee(), v)))
                .cta(lien.isEmpty() ? null : new EmailCta(bouton.isEmpty() ? "Ouvrir dans QualiSira" : bouton, lien))
                .reason(vide(texte(c.motif(), v)))
                .build();
    }

    /** Un texte rempli : passages facultatifs résolus, variables remplacées, blancs resserrés. */
    static String texte(String gabarit, Map<String, String> v) {
        if (gabarit == null || gabarit.isBlank()) {
            return "";
        }
        Matcher facultatif = FACULTATIF.matcher(gabarit);
        StringBuilder resolu = new StringBuilder();
        while (facultatif.find()) {
            String passage = facultatif.group(1);
            boolean complet = true;
            Matcher nom = VARIABLE.matcher(passage);
            while (nom.find()) {
                if (valeur(v, nom.group(1)).isEmpty()) {
                    complet = false;
                    break;
                }
            }
            facultatif.appendReplacement(resolu, Matcher.quoteReplacement(complet ? passage : ""));
        }
        facultatif.appendTail(resolu);

        Matcher nom = VARIABLE.matcher(resolu.toString());
        StringBuilder rempli = new StringBuilder();
        while (nom.find()) {
            String cle = nom.group(1);
            nom.appendReplacement(rempli, Matcher.quoteReplacement(
                    v.containsKey(cle) || VARIABLES.contains(cle) ? valeur(v, cle) : nom.group()));
        }
        nom.appendTail(rempli);
        return rempli.toString().replaceAll("[ \\t]{2,}", " ").replaceAll(" ([,.])", "$1").strip();
    }

    private static String valeur(Map<String, String> v, String cle) {
        String valeur = v.get(cle);
        // Une valeur sur une ligne : un retour à la ligne saisi ne doit pas casser une phrase.
        return valeur == null ? "" : valeur.replaceAll("\\s*[\\r\\n]+\\s*", " ").strip();
    }

    private static String premier(String a, String b) {
        if (a != null && !a.isBlank()) {
            return a.strip();
        }
        return b != null && !b.isBlank() ? b.strip() : null;
    }

    private static String vide(String valeur) {
        return valeur == null || valeur.isEmpty() ? null : valeur;
    }
}
