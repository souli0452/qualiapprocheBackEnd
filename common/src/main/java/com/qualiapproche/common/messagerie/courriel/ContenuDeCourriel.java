package com.qualiapproche.common.messagerie.courriel;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;
import java.util.Objects;

/**
 * Le contenu d'un modèle de courriel, tel qu'un administrateur le rédige : des textes, pas de HTML.
 * Le moteur de circuits le met en page dans le gabarit maître QualiSira au moment de l'envoi.
 *
 * <p>Chaque texte admet des variables entre accolades — {@code {fullName}}, {@code {numeroNc}},
 * {@code {auteur}}, {@code {observation}}, {@code {etape}}… — et des <b>passages facultatifs</b>
 * entre crochets : {@code [ par {auteur}]} disparaît en entier si l'une de ses variables est vide,
 * au lieu de laisser « soumise par . ».</p>
 *
 * @param ton            sévérité, qui fixe les couleurs ; {@code INFO} si absente
 * @param module         badge de l'en-tête (« Non-Conformité », « GED »…)
 * @param kicker         catégorie, en pilule au-dessus du titre
 * @param titre          titre principal ; seul champ obligatoire
 * @param paragraphes    paragraphes du message ; un paragraphe vide après substitution est omis
 * @param encadre        encadré principal, omis si sa valeur est vide
 * @param lignes         lignes clé / valeur du récapitulatif, omises si leur valeur est vide
 * @param actionProposee action proposée, facultative
 * @param libelleBouton  libellé du bouton ; il mène toujours au dossier ({@code {link}})
 * @param motif          motif d'envoi, en pied de page
 */
@JsonIgnoreProperties(ignoreUnknown = true)
@Schema(description = "Contenu d'un modèle de courriel, mis en page dans le gabarit maître QualiSira. "
        + "Les textes admettent des variables ({fullName}, {numeroNc}, {reference}, {auteur}, {observation}, "
        + "{etape}) et des passages facultatifs entre crochets, retirés si l'une de leurs variables est vide.")
public record ContenuDeCourriel(
        @Schema(description = "Sévérité : INFO, WARNING, DANGER, SUCCESS ou NEUTRAL.", example = "INFO")
        EmailTone ton,
        @Schema(example = "Non-Conformité") String module,
        @Schema(example = "Non-conformité soumise") String kicker,
        @Schema(example = "Une non-conformité a été soumise à votre processus") String titre,
        @Schema(example = "[\"Une non-conformité vient d'être soumise[ par {auteur}].\"]") List<String> paragraphes,
        Encadre encadre,
        List<Ligne> lignes,
        String actionProposee,
        @Schema(example = "Prendre connaissance de la non-conformité") String libelleBouton,
        String motif) {

    public ContenuDeCourriel {
        if (ton == null) {
            ton = EmailTone.INFO;
        }
        paragraphes = paragraphes == null ? List.of() : paragraphes.stream().filter(Objects::nonNull).toList();
        lignes = lignes == null ? List.of() : lignes.stream().filter(Objects::nonNull).toList();
    }

    /** L'encadré principal : un détail mis en avant, ou une référence en chasse fixe. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Encadre(
            @Schema(description = "CALLOUT (encadré coloré) ou REFERENCE (chasse fixe).", example = "REFERENCE")
            EmailHighlight.Type type,
            @Schema(example = "Référence") String libelle,
            @Schema(example = "{numeroNc}") String valeur,
            String precision) {
    }

    /** Une ligne clé / valeur du récapitulatif. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Ligne(@Schema(example = "Motif invoqué") String libelle,
                        @Schema(example = "{observation}") String valeur) {
    }
}
