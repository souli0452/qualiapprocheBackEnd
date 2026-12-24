package com.qualiapproche.contexte.dto;

import com.qualiapproche.contexte.enumeration.NiveauPertinence;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** La déclaration entière est attendue. */
public record ClimatSaisie(
        @Schema(description = "Quatre au moins pour soumettre ; chaque axe une seule fois.")
        List<AxeSaisie> axes,
        @Schema(description = "Exigée pour soumettre.")
        NiveauPertinence decision,
        @Schema(description = "Cent caractères au moins pour soumettre.", maxLength = 4000)
        String justification,
        @Schema(maxLength = 4000)
        String consequences,
        @Schema(maxLength = 4000)
        String surveillance,
        @Schema(description = "Exigée pour soumettre ; à 24 mois au plus.")
        LocalDate dateReexamen,
        Set<UUID> processusIds,
        Set<UUID> enjeuIds,
        Set<UUID> risqueIds,
        Set<UUID> opportuniteIds) {
}
