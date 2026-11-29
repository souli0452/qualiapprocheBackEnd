package com.qualiapproche.planification.pilotage.tableaudebord;

import com.qualiapproche.planification.pilotage.calcul.Fenetre;
import com.qualiapproche.planification.pilotage.calcul.TypeFenetre;

import java.time.LocalDate;

/** Une fenêtre du sélecteur « Période de suivi » ; la clé se renvoie telle quelle. */
public record FenetreDto(String cle, TypeFenetre type, String libelle, LocalDate debut, LocalDate fin) {

    static FenetreDto de(Fenetre f) {
        return new FenetreDto(f.cle(), f.type(), f.libelle(), f.debut(), f.fin());
    }
}
