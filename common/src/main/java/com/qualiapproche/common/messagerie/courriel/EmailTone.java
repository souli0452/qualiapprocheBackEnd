package com.qualiapproche.common.messagerie.courriel;

import lombok.Getter;

/**
 * La sévérité d'un courriel, et les couleurs qu'elle impose au gabarit maître : barre d'accent,
 * pilule, encadré et bouton.
 *
 * <p>Les couleurs vivent ici, et non dans chaque gabarit : un ton se lit d'un coup d'œil parce
 * qu'il a la même couleur dans tous les modules.</p>
 */
@Getter
public enum EmailTone {

    /** Non-conformité, GED, audit standard. Ton par défaut. */
    INFO("#0084ca", "#f0f9ff", "#bae6fd", "#0369a1", "#f0f9ff", "#0084ca"),
    /** Alerte critique de pilotage, échéance dépassée. */
    DANGER("#dc2626", "#fef2f2", "#fecaca", "#b91c1c", "#fef2f2", "#dc2626"),
    /** Rappel de saisie, vigilance, retard proche. */
    WARNING("#d97706", "#fffbeb", "#fde68a", "#b45309", "#fffbeb", "#d97706"),
    /** Création de compte, sécurité, mot de passe. */
    NEUTRAL("#334155", "#f1f5f9", "#cbd5e1", "#334155", "#f8fafc", "#0f294a"),
    /** Validation, clôture, confirmation. */
    SUCCESS("#059669", "#ecfdf5", "#a7f3d0", "#047857", "#ecfdf5", "#059669");

    private final String accent;
    private final String kickerBg;
    private final String kickerBorder;
    private final String kickerText;
    private final String calloutBg;
    private final String ctaBg;

    EmailTone(String accent, String kickerBg, String kickerBorder, String kickerText, String calloutBg, String ctaBg) {
        this.accent = accent;
        this.kickerBg = kickerBg;
        this.kickerBorder = kickerBorder;
        this.kickerText = kickerText;
        this.calloutBg = calloutBg;
        this.ctaBg = ctaBg;
    }
}
