package com.qualiapproche.contexte.dto;

import com.qualiapproche.contexte.enumeration.NiveauPriorite;
import com.qualiapproche.contexte.enumeration.StrategieRelation;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record PIModificationSaisie(
        @NotBlank @Size(max = 200) String denomination,
        @Size(max = 20) String acronyme,
        @Size(max = 100) String secteurActivite,
        @Size(max = 80) String pays,
        @Size(max = 255) String siteWeb,
        @Size(max = 500) String coordonnees,
        @Size(max = 200) String interlocuteur,
        boolean confidentiel,
        String observations,
        // Absents, les responsables, la stratégie et la priorité en place sont conservés.
        UUID responsableId,
        UUID responsableSurveillanceId,
        StrategieRelation strategieRelation,
        NiveauPriorite priorite) { }
