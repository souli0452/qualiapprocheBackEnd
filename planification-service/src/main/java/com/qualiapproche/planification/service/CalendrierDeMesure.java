package com.qualiapproche.planification.service;

import com.qualiapproche.planification.enumeration.FrequenceMesure;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Le découpage d'un exercice en périodes de mesure (UC-22) : de la date de début de l'exercice,
 * par pas de la fréquence, jusqu'à sa date de fin. La dernière période s'arrête à la fin de
 * l'exercice, même si le pas l'aurait menée plus loin.
 *
 * <p>Seules sont attendues les périodes qui finissent après la mise en suivi de l'indicateur : un
 * indicateur suivi depuis octobre n'a pas de mesure de janvier à attendre.</p>
 *
 * <p>Échéance de saisie = fin de période + délai.</p>
 */
public final class CalendrierDeMesure {

    private static final String[] MOIS = {"Janv.", "Févr.", "Mars", "Avr.", "Mai", "Juin",
        "Juil.", "Août", "Sept.", "Oct.", "Nov.", "Déc."};

    /** Une période attendue, avant d'être enregistrée. */
    public record Periode(String libelle, LocalDate dateDebut, LocalDate dateFin, LocalDate dateEcheance) {
    }

    private CalendrierDeMesure() {
    }

    public static List<Periode> periodes(LocalDate debutExercice, LocalDate finExercice, int anneeExercice,
                                         FrequenceMesure frequence, int delaiJours, LocalDate miseEnSuivi) {
        List<Periode> periodes = new ArrayList<>();
        LocalDate debut = debutExercice;
        int rang = 1;
        while (!debut.isAfter(finExercice)) {
            LocalDate fin = debut.plusMonths(frequence.nbMois()).minusDays(1);
            if (fin.isAfter(finExercice)) {
                fin = finExercice;
            }
            if (miseEnSuivi == null || !fin.isBefore(miseEnSuivi)) {
                periodes.add(new Periode(libelle(frequence, rang, debut, anneeExercice), debut, fin, fin.plusDays(delaiJours)));
            }
            debut = fin.plusDays(1);
            rang++;
        }
        return periodes;
    }

    private static String libelle(FrequenceMesure frequence, int rang, LocalDate debut, int annee) {
        return switch (frequence) {
            case MENSUELLE -> MOIS[debut.getMonthValue() - 1] + " " + debut.getYear();
            case TRIMESTRIELLE -> "T" + rang + " " + annee;
            case SEMESTRIELLE -> "S" + rang + " " + annee;
            case ANNUELLE -> "Exercice " + annee;
        };
    }
}
