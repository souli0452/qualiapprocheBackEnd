package com.qualiapproche.contexte.pip.integration;

import java.util.UUID;

public record PartieInteresseeModifieeEvent(
        UUID partieInteresseeId,
        UUID directionId,
        String denomination,
        String statut) { }
