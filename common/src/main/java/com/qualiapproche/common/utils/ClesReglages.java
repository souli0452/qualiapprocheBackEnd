package com.qualiapproche.common.utils;

/**
 * Clés des réglages de l'organisation que le code lit.
 *
 * <p>Un réglage est désigné par sa clé, et rien ne signale une clé mal orthographiée : la lecture
 * rend simplement du vide, et le pied de page part sans téléphone, ou le courriel sans copie. Les
 * services qui sèment ces réglages et ceux qui les lisent citent donc la même constante.</p>
 *
 * <p>Seules les clés utilisées par du code figurent ici. Celles que l'organisation ajoute depuis
 * l'écran de configuration n'ont pas à y être : personne ne les lit dans le code.</p>
 */
public final class ClesReglages {

    /** Nom de l'organisation, au bas des courriels. */
    public static final String ORGANISATION_NOM = "ORGANISATION_NOM";

    /** Adresse de réponse proposée au bas des courriels. */
    public static final String CONTACT_EMAIL = "CONTACT_EMAIL";

    /** Téléphone affiché au bas des courriels. */
    public static final String CONTACT_TELEPHONE = "CONTACT_TELEPHONE";

    /** Adresse postale affichée au bas des courriels. */
    public static final String ADRESSE_POSTALE = "ADRESSE_POSTALE";

    /** Site institutionnel, en lien au bas des courriels. */
    public static final String SITE_WEB = "SITE_WEB";

    /** Adresse de l'image du logo, affichée au bas des courriels. */
    public static final String LOGO_URL = "LOGO_URL";

    /** Nom complet du responsable qualité. */
    public static final String RESPONSABLE_QUALITE_NOM = "RESPONSABLE_QUALITE_NOM";

    /** Courriel du responsable qualité, mis en copie des imputations de non-conformité. */
    public static final String RESPONSABLE_QUALITE_EMAIL = "RESPONSABLE_QUALITE_EMAIL";

    /** Nombre de jours avant échéance à partir duquel un rappel de plan d'action est envoyé. */
    public static final String RAPPEL_ECHEANCE_JOURS = "RAPPEL_ECHEANCE_JOURS";

    /** Exige une déclaration ou la réponse « aucun risque identifié » à la clôture d'une NC. */
    public static final String REMONTEE_NC_OBLIGATOIRE = "REMONTEE_NC_OBLIGATOIRE";

    /** Heure (HH:mm) de la relance des délais de traitement des risques. */
    public static final String RISQUES_DELAIS_HEURE = "RISQUES_DELAIS_HEURE";

    /** Heure (HH:mm) de la réouverture des risques dont la revue est échue. */
    public static final String RISQUES_REVUES_HEURE = "RISQUES_REVUES_HEURE";

    /** Heure (HH:mm) du rappel des mesures d'indicateurs (KRI) dues. */
    public static final String RISQUES_MESURES_HEURE = "RISQUES_MESURES_HEURE";

    /** Heure (HH:mm) de la reprise des opportunités à réexaminer. */
    public static final String OPPORTUNITES_REEXAMENS_HEURE = "OPPORTUNITES_REEXAMENS_HEURE";

    /** Heure (HH:mm) de l'alerte sur les remontées non qualifiées à temps. */
    public static final String REMONTEES_HORS_DELAI_HEURE = "REMONTEES_HORS_DELAI_HEURE";

    /** Active ou coupe les relances des étapes en retard : OUI ou NON. */
    public static final String WORKFLOW_RELANCES_ACTIF = "WORKFLOW_RELANCES_ACTIF";

    /** Heure (HH:mm) des relances des étapes en retard. */
    public static final String WORKFLOW_RELANCES_HEURE = "WORKFLOW_RELANCES_HEURE";

    /** Fuseau horaire dans lequel se lit l'heure des relances des étapes. */
    public static final String WORKFLOW_RELANCES_FUSEAU = "WORKFLOW_RELANCES_FUSEAU";

    /** Jours avant l'échéance d'une étape auxquels part la première relance. */
    public static final String WORKFLOW_RELANCE_R1_JOURS = "WORKFLOW_RELANCE_R1_JOURS";

    /** Jours après l'échéance d'une étape avant la deuxième relance. */
    public static final String WORKFLOW_RELANCE_R2_JOURS = "WORKFLOW_RELANCE_R2_JOURS";

    /** Jours après l'échéance d'une étape avant l'escalade. */
    public static final String WORKFLOW_ESCALADE_JOURS = "WORKFLOW_ESCALADE_JOURS";

    private ClesReglages() {
    }
}
