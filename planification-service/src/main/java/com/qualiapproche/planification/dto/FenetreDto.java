package com.qualiapproche.planification.dto;

import com.qualiapproche.planification.enumeration.TypeFenetre;

import java.time.LocalDate;

/** Une fenêtre du sélecteur « Période de suivi » ; la clé se renvoie telle quelle. */
public record FenetreDto(String cle, TypeFenetre type, String libelle, LocalDate debut, LocalDate fin) {

    public static FenetreDto de(Fenetre f) {
        return new FenetreDto(f.cle(), f.type(), f.libelle(), f.debut(), f.fin());
    }
}
