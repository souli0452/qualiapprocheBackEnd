package com.qualiapproche.common.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Collecte des risques et opportunités au moment de clôturer une non-conformité.")
public class RemonteesDeClotureDto {
    @Builder.Default
    private List<DeclarationRemonteeDto> declarations = new ArrayList<>();

    @Schema(description = "Réponse explicite obligatoire lorsqu'aucune déclaration n'est faite et que le paramétrage exige la collecte.")
    private Boolean aucunRisqueIdentifie;

    @Schema(description = "Vrai si la clôture exige au moins une déclaration ou la case « aucun risque identifié ».")
    private boolean declarationObligatoire;
}
