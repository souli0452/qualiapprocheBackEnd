package com.qualiapproche.workflow.service;

import com.qualiapproche.workflow.model.WorkflowStep;

import java.time.DayOfWeek;
import java.time.LocalDate;

/**
 * Le calcul des échéances d'étape, en jours ouvrés ou calendaires selon l'étape.
 *
 * <p>Ouvrés : du lundi au vendredi. Les jours fériés ne sont pas connus en V1.</p>
 */
public final class EcheanceDEtape {

    private EcheanceDEtape() {
    }

    /** L'échéance d'une étape où le dossier est entré ce jour-là, ou {@code null} sans délai. */
    public static LocalDate de(WorkflowStep etape, LocalDate entree) {
        return etape.getDelaiJours() == null || entree == null
                ? null : decaler(entree, etape.getDelaiJours(), etape.isDelaiOuvre());
    }

    /** Avance, ou recule si {@code jours} est négatif, d'autant de jours ouvrés ou calendaires. */
    public static LocalDate decaler(LocalDate date, int jours, boolean ouvres) {
        if (!ouvres) {
            return date.plusDays(jours);
        }
        int pas = Integer.signum(jours);
        LocalDate resultat = date;
        for (int restants = Math.abs(jours); restants > 0;) {
            resultat = resultat.plusDays(pas);
            if (resultat.getDayOfWeek() != DayOfWeek.SATURDAY && resultat.getDayOfWeek() != DayOfWeek.SUNDAY) {
                restants--;
            }
        }
        return resultat;
    }
}
