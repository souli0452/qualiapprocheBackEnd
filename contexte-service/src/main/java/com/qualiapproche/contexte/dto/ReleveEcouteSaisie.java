package com.qualiapproche.contexte.dto;

import com.qualiapproche.contexte.enumeration.CanalEchange;
import com.qualiapproche.contexte.enumeration.NiveauSatisfaction;
import com.qualiapproche.contexte.enumeration.TypeInteraction;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.UUID;

public record ReleveEcouteSaisie(
        @NotNull UUID partieInteresseeId,
        @NotNull LocalDate dateReleve,
        @NotNull TypeInteraction typeInteraction,
        CanalEchange canal,
        @NotNull UUID animateurId,
        String participantsIds,
        String participantsNoms,
        @NotNull @Size(min = 10, max = 2000) String synthese,
        NiveauSatisfaction satisfactionPercue,
        String signaux,
        String suites) {
}
