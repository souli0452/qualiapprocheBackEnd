package com.qualiapproche.contexte.messagerie;

import java.util.UUID;

public record ExigencePIModifieeEvent(
        UUID exigenceId,
        UUID partieInteresseeId,
        UUID directionId,
        String reference,
        String statut) { }
