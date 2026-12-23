package com.qualiapproche.planification.dto;

import com.qualiapproche.planification.enumeration.TypeFenetre;
import com.qualiapproche.planification.service.CalendrierDeMesure;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Une fenêtre de suivi de l'exercice (« Oct. 2026 », « T4 2026 », « Exercice 2026 »).
 *
 * <p>Les fenêtres découpent l'exercice comme les périodes de mesure le découpent : même calendrier,
 * pour qu'une fenêtre trimestrielle tombe exactement sur les périodes d'un indicateur trimestriel.</p>
 *
 * @param cle ce que l'écran renvoie pour choisir la fenêtre : {@code TYPE:date de début}
 */
public record Fenetre(String cle, TypeFenetre type, String libelle, LocalDate debut, LocalDate fin) {

    /** Toutes les fenêtres d'un exercice, du mois à l'exercice entier. */
    public static List<Fenetre> de(LocalDate debutExercice, LocalDate finExercice, int annee) {
        List<Fenetre> fenetres = new ArrayList<>();
        for (TypeFenetre type : TypeFenetre.values()) {
            CalendrierDeMesure.periodes(debutExercice, finExercice, annee, type.decoupage(), 0, null)
                    .forEach(p -> fenetres.add(new Fenetre(type.name() + ":" + p.dateDebut(), type, p.libelle(),
                            p.dateDebut(), p.dateFin())));
        }
        return fenetres;
    }
}
