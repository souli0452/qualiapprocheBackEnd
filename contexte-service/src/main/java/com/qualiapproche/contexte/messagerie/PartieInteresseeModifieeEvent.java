package com.qualiapproche.contexte.messagerie;

import java.util.UUID;

public record PartieInteresseeModifieeEvent(
        UUID partieInteresseeId,
        UUID directionId,
        String denomination,
        String statut) { }
