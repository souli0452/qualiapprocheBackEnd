package com.qualiapproche.contexte.pip.registre;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PIModificationSaisie(
        @NotBlank @Size(max = 200) String denomination,
        @Size(max = 20) String acronyme,
        @Size(max = 100) String secteurActivite,
        @Size(max = 80) String pays,
        @Size(max = 255) String siteWeb,
        @Size(max = 500) String coordonnees,
        @Size(max = 200) String interlocuteur,
        boolean confidentiel,
        String observations) {}
