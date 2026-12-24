package com.qualiapproche.contexte.pip.registre;

import jakarta.validation.constraints.NotNull;

public record ExigenceStatutSaisie(@NotNull StatutExigence statut, String motif) {}
