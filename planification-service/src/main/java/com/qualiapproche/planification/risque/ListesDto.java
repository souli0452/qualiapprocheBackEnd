package com.qualiapproche.planification.risque;

import com.qualiapproche.planification.risque.reglages.Acceptabilite;
import com.qualiapproche.planification.risque.reglages.AxeEchelle;
import com.qualiapproche.planification.risque.reglages.RegleCalcul;
import com.qualiapproche.planification.risque.restitution.TypeRapport;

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

    static ListesDto toutes() {
        return new ListesDto(ValeurDto.toutes(StatutRisque.values()), ValeurDto.toutes(SourceIdentification.values()),
                ValeurDto.toutes(OptionTraitement.values()), ValeurDto.toutes(TypeCotation.values()),
                ValeurDto.toutes(NiveauCriticite.values()), ValeurDto.toutes(RegleCalcul.values()),
                ValeurDto.toutes(AxeEchelle.values()), ValeurDto.toutes(Acceptabilite.values()),
                ValeurDto.toutes(TypeMoyenMaitrise.values()), ValeurDto.toutes(EfficaciteMoyen.values()),
                ValeurDto.toutes(TypeRapport.values()));
    }
}
