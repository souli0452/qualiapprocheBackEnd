package com.qualiapproche.common.messagerie;

/**
 * Les files de la messagerie, et les types logiques de leurs messages : en un seul endroit, pour
 * qu'une faute de frappe ne crée pas une file que personne n'écoute.
 *
 * <p>Toutes commencent par {@code qualisira.} : c'est ce préfixe que les réglages du courtier
 * (livraisons avant rebut, attente croissante) visent.</p>
 */
public final class AdressesMessagerie {

    /** Les courriels à remettre ; workflow-service les consomme et les envoie par SMTP. */
    public static final String COURRIELS = "qualisira.courriels.envoi";

    /** Préfixe des rappels du circuit : un service métier par file. */
    private static final String RAPPELS_DU_CIRCUIT = "qualisira.circuit.rappels.";

    public static final String SERVICE_AMELIORATION = "amelioration-service";
    public static final String SERVICE_SUPPORT = "support-service";
    public static final String SERVICE_PLANIFICATION = "planification-service";
    public static final String SERVICE_CONTEXTE = "contexte-service";
    public static final String SERVICE_EVALUATION = "evaluation-service";

    /** Les rappels du circuit adressés à amelioration-service (non-conformités, plans d'action). */
    public static final String RAPPELS_AMELIORATION = RAPPELS_DU_CIRCUIT + SERVICE_AMELIORATION;
    /** Les rappels du circuit adressés à support-service (documents, demandes). */
    public static final String RAPPELS_SUPPORT = RAPPELS_DU_CIRCUIT + SERVICE_SUPPORT;
    /**
     * Les rappels du circuit adressés à planification-service : résultats de mesure du pilotage,
     * risques et opportunités du registre.
     */
    public static final String RAPPELS_PLANIFICATION = RAPPELS_DU_CIRCUIT + SERVICE_PLANIFICATION;

    /** Les rappels du circuit adressés à contexte-service : les enjeux internes et externes. */
    public static final String RAPPELS_CONTEXTE = RAPPELS_DU_CIRCUIT + SERVICE_CONTEXTE;

    /** Les rappels du circuit adressés à evaluation-service : programmes d'audit, leurs modifications, rapports. */
    public static final String RAPPELS_EVALUATION = RAPPELS_DU_CIRCUIT + SERVICE_EVALUATION;

    /** Les écarts d'audit publiés, d'evaluation-service vers amelioration-service, qui en ouvre les dossiers. */
    public static final String ECARTS_D_AUDIT = "qualisira.audit.ecarts";
    /** En retour, le dossier ouvert pour chaque écart, qu'evaluation-service inscrit sur lui. */
    public static final String ECARTS_D_AUDIT_TRANSMIS = "qualisira.audit.ecarts.transmis";

    /** Les faits qu'un module déclare sur ses dossiers, vers le moteur de circuit. */
    public static final String FAITS_DES_DOSSIERS = "qualisira.circuit.faits";
    /** Ce que les modules disent de leurs dossiers, pour les courriels du moteur de circuit. */
    public static final String DESCRIPTIONS_DES_DOSSIERS = "qualisira.circuit.descriptions";
    /** Les courriels qu'un module demande au moteur, hors de tout franchissement d'étape. */
    public static final String DEMANDES_DE_COURRIEL = "qualisira.courriels.demandes";
    /** Les dossiers supprimés chez leur module, que le moteur oublie. */
    public static final String RESSOURCES_SUPPRIMEES = "qualisira.circuit.ressources-supprimees";
    /** Les notifications qu'un module dépose dans la boîte de réception de quelqu'un. */
    public static final String DEPOTS_DE_NOTIFICATION = "qualisira.notifications.depots";
    /** Les risques et opportunités déclarés à la clôture d'une NC, vers planification-service. */
    public static final String REMONTEES_DECLAREES = "qualisira.remontees.declarees";
    /** Leur qualification en retour, vers amelioration-service. */
    public static final String REMONTEES_TRAITEES = "qualisira.remontees.traitees";

    /** Le registre validé des enjeux d'une direction a changé : de contexte-service vers planification-service. */
    public static final String ENJEUX_MODIFIES = "qualisira.enjeux.modifies";

    /** Une fiche PI ou une exigence a changé d'état : de contexte-service vers les consommateurs. */
    public static final String PI_MODIFIES = "qualisira.pip.modifies";

    public static final String TYPE_PI_MODIFIEE = "pi-modifiee";
    public static final String TYPE_EXIGENCE_PI_MODIFIEE = "exigence-pi-modifiee";

    /** Ce qui arrive aux risques et opportunités liés à un enjeu : de planification-service vers contexte-service. */
    public static final String RISQUES_LIES = "qualisira.risques.lies";

    /** Propriété JMS qui porte le type logique du message (et non un nom de classe). */
    public static final String PROPRIETE_TYPE = "_type";
    /** Propriété JMS qui porte l'identifiant de la ligne d'outbox : clé de dédoublonnage du consommateur. */
    public static final String PROPRIETE_IDENTIFIANT = "qualisiraMessageId";

    public static final String TYPE_COURRIEL = "courriel";
    /**
     * Un courriel qui porte un secret (mot de passe temporaire, lien de vérification ou de
     * réinitialisation) : son contenu est effacé de la boîte d'envoi dès sa publication.
     */
    public static final String TYPE_COURRIEL_CONFIDENTIEL = "courriel-confidentiel";
    public static final String TYPE_RAPPEL_CIRCUIT = "rappel-circuit";
    public static final String TYPE_ECART_D_AUDIT = "ecart-audit";
    public static final String TYPE_ECART_D_AUDIT_TRANSMIS = "ecart-audit-transmis";
    public static final String TYPE_FAIT_DU_DOSSIER = "fait-dossier";
    public static final String TYPE_DESCRIPTION_DU_DOSSIER = "description-dossier";
    public static final String TYPE_DEMANDE_DE_COURRIEL = "demande-courriel";
    public static final String TYPE_RESSOURCE_SUPPRIMEE = "ressource-supprimee";
    public static final String TYPE_DEPOT_DE_NOTIFICATION = "depot-notification";
    public static final String TYPE_REMONTEE_DECLAREE = "remontee-declaree";
    public static final String TYPE_REMONTEE_TRAITEE = "remontee-traitee";
    public static final String TYPE_ENJEU_MODIFIE = "enjeu-modifie";
    public static final String TYPE_RISQUE_LIE_MODIFIE = "risque-lie-modifie";

    private AdressesMessagerie() {
    }

    /** Vrai si le contenu de ce type de message ne doit pas survivre à sa publication. */
    public static boolean estConfidentiel(String type) {
        return TYPE_COURRIEL_CONFIDENTIEL.equals(type);
    }

    /** La file des rappels pour un type de ressource du circuit, ou {@code null} si aucun service ne le suit. */
    public static String rappelsPour(String typeRessource) {
        if (typeRessource == null) {
            return null;
        }
        return switch (typeRessource.toUpperCase()) {
            case "DOCUMENT", "DEMANDE_DOCUMENT" -> RAPPELS_SUPPORT;
            case "NON_CONFORMITE", "PLAN_ACTION" -> RAPPELS_AMELIORATION;
            case "RESULTAT_MESURE", "RISQUE", "OPPORTUNITE", "ACTION_RISQUE", "ACTION_OPPORTUNITE" -> RAPPELS_PLANIFICATION;
            case "ENJEU", "ACTION_ENJEU" -> RAPPELS_CONTEXTE;
            case "PROGRAMME_AUDIT", "MODIFICATION_PROGRAMME", "RAPPORT_AUDIT" -> RAPPELS_EVALUATION;
            case "PI_QUALIFICATION", "PI_REVUE", "PI_CONFLIT" -> RAPPELS_CONTEXTE;
            default -> null;
        };
    }
}
