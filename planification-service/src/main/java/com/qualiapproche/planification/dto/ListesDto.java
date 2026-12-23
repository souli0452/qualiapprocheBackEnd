package com.qualiapproche.planification.dto;

import com.qualiapproche.planification.enumeration.Acceptabilite;
import com.qualiapproche.planification.enumeration.AxeEchelle;
import com.qualiapproche.planification.enumeration.EfficaciteMoyen;
import com.qualiapproche.planification.enumeration.NiveauCriticite;
import com.qualiapproche.planification.enumeration.OptionTraitement;
import com.qualiapproche.planification.enumeration.RegleCalcul;
import com.qualiapproche.planification.enumeration.SourceIdentification;
import com.qualiapproche.planification.enumeration.StatutRisque;
import com.qualiapproche.planification.enumeration.TypeCotation;
import com.qualiapproche.planification.enumeration.TypeMoyenMaitrise;
import com.qualiapproche.planification.enumeration.TypeRapport;

import java.util.List;

/** Les listes fixes du module, pour les formulaires et les filtres. */
public record ListesDto(
        List<ValeurDto> statuts,
        List<ValeurDto> sources,
        List<ValeurDto> optionsTraitement,
        List<ValeurDto> typesCotation,
        List<ValeurDto> niveaux,
        List<ValeurDto> reglesCalcul,
        List<ValeurDto> axes,
        List<ValeurDto> acceptabilites,
        List<ValeurDto> typesMoyenMaitrise,
        List<ValeurDto> efficacites,
        List<ValeurDto> rapports) {

    public static ListesDto toutes() {
        return new ListesDto(ValeurDto.toutes(StatutRisque.values()), ValeurDto.toutes(SourceIdentification.values()),
                ValeurDto.toutes(OptionTraitement.values()), ValeurDto.toutes(TypeCotation.values()),
                ValeurDto.toutes(NiveauCriticite.values()), ValeurDto.toutes(RegleCalcul.values()),
                ValeurDto.toutes(AxeEchelle.values()), ValeurDto.toutes(Acceptabilite.values()),
                ValeurDto.toutes(TypeMoyenMaitrise.values()), ValeurDto.toutes(EfficaciteMoyen.values()),
                ValeurDto.toutes(TypeRapport.values()));
    }
}
