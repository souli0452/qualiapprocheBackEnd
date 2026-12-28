package com.qualiapproche.contexte.pip.dto;

import com.qualiapproche.contexte.pip.enumeration.NaturePI;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record PICreationSaisie(
        @NotBlank @Size(max = 200) String denomination,
        @Size(max = 20) String acronyme,
        @NotNull NaturePI nature,
        @Size(max = 100) String secteurActivite,
        @Size(max = 80) String pays,
        @Size(max = 255) String siteWeb,
        @Size(max = 500) String coordonnees,
        @Size(max = 200) String interlocuteur,
        boolean confidentiel,
        String observations,
        // La personne qui répond de la fiche et reçoit ses rappels ; à défaut, son déclarant.
        UUID responsableId,
        UUID responsableSurveillanceId) { }
