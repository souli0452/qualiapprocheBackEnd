package com.qualiapproche.contexte.dto;

import com.qualiapproche.contexte.enumeration.NiveauPertinence;
import com.qualiapproche.contexte.enumeration.Tendance;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.Map;

/** Des notes à coter sans rien enregistrer ; la décision et la tendance éclairent la priorité proposée. */
public record SimulationSaisie(
        @Schema(description = "Une note de 0 à 4 par code de critère, tous notés.", requiredMode = Schema.RequiredMode.REQUIRED)
        Map<String, Integer> notes,
        NiveauPertinence decision,
        Tendance tendance) {
}
