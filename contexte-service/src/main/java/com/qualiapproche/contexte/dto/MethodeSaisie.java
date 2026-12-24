package com.qualiapproche.contexte.dto;

import com.qualiapproche.contexte.entities.Critere;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.util.List;

public record MethodeSaisie(
        @Schema(description = "Au-dessus du seuil « à examiner ».", requiredMode = Schema.RequiredMode.REQUIRED, minimum = "0", maximum = "100")
        BigDecimal seuilPertinent,
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minimum = "0", maximum = "100")
        BigDecimal seuilAExaminer,
        @Schema(description = "Au moins égal au seuil « pertinent ».", requiredMode = Schema.RequiredMode.REQUIRED, minimum = "0", maximum = "100")
        BigDecimal seuilPrioriteHaute,
        @Schema(description = "La somme des poids vaut 100.", requiredMode = Schema.RequiredMode.REQUIRED)
        List<Critere> criteres) {
}
