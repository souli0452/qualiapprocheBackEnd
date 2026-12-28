package com.qualiapproche.evaluation.dto;

import jakarta.validation.Valid;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/** La part rédigée du rapport d'audit : ce que les constats ne disent pas d'eux-mêmes. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RedactionRapportDto {
    private String conclusions;
    private String recommandations;
    /** Les rubriques ajoutées, dans l'ordre d'affichage ; absentes de la requête, elles restent en l'état. */
    @Valid
    private List<RubriqueRapportDto> rubriques;
}
