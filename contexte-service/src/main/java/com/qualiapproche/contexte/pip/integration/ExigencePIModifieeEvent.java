package com.qualiapproche.contexte.pip.integration;

import java.util.UUID;

public record ExigencePIModifieeEvent(
        UUID exigenceId,
        UUID partieInteresseeId,
        UUID directionId,
        String reference,
        String statut) { }
