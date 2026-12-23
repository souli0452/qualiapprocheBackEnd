package com.qualiapproche.common.utils;

import java.time.DateTimeException;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Lecture des réglages qui pilotent les tâches planifiées : heure, fuseau, activation, délai.
 *
 * <p>L'écran qui les enregistre et les services qui les lisent partagent ces règles : ce que le
 * premier accepte, les seconds savent le lire. Une valeur illisible rend un {@code Optional} vide,
 * et le lecteur retombe sur sa valeur par défaut — une faute de frappe n'arrête pas une tâche.</p>
 */
public final class FormatsDesReglages {

    /** Au-delà d'un an, un délai de relance est une faute de frappe. */
    private static final int JOURS_MAXIMUM = 365;

    private static final Pattern HEURE = Pattern.compile("([01]\\d|2[0-3]):[0-5]\\d");
    private static final Pattern JOURS = Pattern.compile("\\d{1,3}");
    private static final Set<String> VRAI = Set.of("true", "oui", "yes", "1");
    private static final Set<String> FAUX = Set.of("false", "non", "no", "0");

    private static final Set<String> CLES_HEURE = Set.of(
            ClesReglages.RISQUES_DELAIS_HEURE, ClesReglages.RISQUES_REVUES_HEURE,
            ClesReglages.RISQUES_MESURES_HEURE, ClesReglages.OPPORTUNITES_REEXAMENS_HEURE,
            ClesReglages.REMONTEES_HORS_DELAI_HEURE, ClesReglages.WORKFLOW_RELANCES_HEURE);
    private static final Set<String> CLES_JOURS = Set.of(
            ClesReglages.WORKFLOW_RELANCE_R1_JOURS, ClesReglages.WORKFLOW_RELANCE_R2_JOURS,
            ClesReglages.WORKFLOW_ESCALADE_JOURS);

    private FormatsDesReglages() {
    }

    /** Une heure du jour, écrite {@code 06:15}. */
    public static Optional<LocalTime> heure(String valeur) {
        return texte(valeur).filter(v -> HEURE.matcher(v).matches()).map(LocalTime::parse);
    }

    /** Un fuseau connu de Java, écrit {@code Africa/Ouagadougou}. */
    public static Optional<ZoneId> fuseau(String valeur) {
        try {
            return texte(valeur).map(ZoneId::of);
        } catch (DateTimeException e) {
            return Optional.empty();
        }
    }

    /** Un oui ou un non, sous ses écritures courantes. */
    public static Optional<Boolean> ouiOuNon(String valeur) {
        return texte(valeur).map(v -> v.toLowerCase(Locale.ROOT))
                .filter(v -> VRAI.contains(v) || FAUX.contains(v))
                .map(VRAI::contains);
    }

    /** Un nombre de jours, de 0 à 365. */
    public static Optional<Integer> jours(String valeur) {
        return texte(valeur).filter(v -> JOURS.matcher(v).matches()).map(Integer::valueOf)
                .filter(v -> v <= JOURS_MAXIMUM);
    }

    /**
     * Ce qui ne va pas dans la valeur saisie pour cette clé, à dire à qui la saisit.
     *
     * @return vide si la valeur convient, si elle n'est pas renseignée, ou si la clé n'a pas de
     *         format imposé
     */
    public static Optional<String> anomalie(String cle, String valeur) {
        if (cle == null || texte(valeur).isEmpty()) {
            return Optional.empty();
        }
        if (CLES_HEURE.contains(cle) && heure(valeur).isEmpty()) {
            return Optional.of("« " + valeur + " » n'est pas une heure. Écrivez-la sur cinq caractères, comme 06:15.");
        }
        if (CLES_JOURS.contains(cle) && jours(valeur).isEmpty()) {
            return Optional.of("« " + valeur + " » n'est pas un nombre de jours compris entre 0 et " + JOURS_MAXIMUM + ".");
        }
        if (ClesReglages.WORKFLOW_RELANCES_ACTIF.equals(cle) && ouiOuNon(valeur).isEmpty()) {
            return Optional.of("« " + valeur + " » n'est pas une réponse admise. Écrivez OUI ou NON.");
        }
        if (ClesReglages.WORKFLOW_RELANCES_FUSEAU.equals(cle) && fuseau(valeur).isEmpty()) {
            return Optional.of("« " + valeur + " » n'est pas un fuseau horaire connu. Exemple : Africa/Ouagadougou.");
        }
        return Optional.empty();
    }

    private static Optional<String> texte(String valeur) {
        return Optional.ofNullable(valeur).map(String::trim).filter(v -> !v.isEmpty());
    }
}
