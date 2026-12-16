package com.qualiapproche.planification.risque;

import java.util.List;

/** Les listes fixes du module, pour les formulaires et les filtres. */
public record ListesDto(
        List<ValeurDto> statuts,
        List<ValeurDto> sources,
        List<ValeurDto> optionsTraitement,
        List<ValeurDto> typesCotation,
        List<ValeurDto> niveaux) {

    static ListesDto toutes() {
        return new ListesDto(ValeurDto.toutes(StatutRisque.values()), ValeurDto.toutes(SourceIdentification.values()),
                ValeurDto.toutes(OptionTraitement.values()), ValeurDto.toutes(TypeCotation.values()),
                ValeurDto.toutes(NiveauCriticite.values()));
    }
}
