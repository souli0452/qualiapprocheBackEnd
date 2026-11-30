package com.qualiapproche.planification.pilotage.calcul;

import com.qualiapproche.planification.pilotage.indicateur.SensPerformance;
import com.qualiapproche.planification.pilotage.parametrage.CodesPilotage;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Les règles de calcul d'un résultat (chapitre 13 du diagramme de classes) : écart, taux
 * d'atteinte, statut. Sans état ni dépendance : l'aperçu de la saisie et le moteur de calcul
 * appliquent les mêmes.
 */
public final class RegleDeCalcul {

    private static final BigDecimal CENT = BigDecimal.valueOf(100);

    private RegleDeCalcul() {
    }

    /** Écart à la cible, dans l'unité de l'indicateur : R − C. */
    public static BigDecimal ecart(BigDecimal valeur, BigDecimal cible) {
        return valeur.subtract(cible);
    }

    /**
     * Taux d'atteinte, en %, plafonné à 100 et jamais négatif : R / C à maximiser, C / R à minimiser.
     *
     * <p>Les divisions par zéro ont une lecture métier : à maximiser, une cible nulle est atteinte
     * par toute valeur positive ; à minimiser, une valeur nulle (zéro incident) atteint toujours
     * la cible.</p>
     */
    public static BigDecimal tauxAtteinte(BigDecimal valeur, BigDecimal cible, SensPerformance sens) {
        BigDecimal taux;
        if (sens == SensPerformance.MAXIMISER) {
            taux = cible.signum() == 0 ? (valeur.signum() >= 0 ? CENT : BigDecimal.ZERO)
                    : valeur.multiply(CENT).divide(cible, 4, RoundingMode.HALF_UP);
        } else {
            taux = valeur.signum() <= 0 ? CENT : cible.multiply(CENT).divide(valeur, 4, RoundingMode.HALF_UP);
        }
        return taux.max(BigDecimal.ZERO).min(CENT).setScale(1, RoundingMode.HALF_UP);
    }

    /**
     * Le statut d'une valeur : Atteint si la cible est respectée, Vigilance entre la cible et le
     * seuil critique (seuil compris), Non atteint au-delà du seuil critique.
     *
     * @return un code de {@link CodesPilotage}
     */
    public static String statut(BigDecimal valeur, BigDecimal cible, BigDecimal seuilCritique, SensPerformance sens) {
        int versCible = sens == SensPerformance.MAXIMISER ? valeur.compareTo(cible) : cible.compareTo(valeur);
        if (versCible >= 0) {
            return CodesPilotage.ATTEINT;
        }
        int versSeuil = sens == SensPerformance.MAXIMISER ? valeur.compareTo(seuilCritique) : seuilCritique.compareTo(valeur);
        return versSeuil >= 0 ? CodesPilotage.VIGILANCE : CodesPilotage.NON_ATTEINT;
    }
}
