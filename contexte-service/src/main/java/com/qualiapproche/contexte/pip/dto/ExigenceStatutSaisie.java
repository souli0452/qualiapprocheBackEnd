package com.qualiapproche.contexte.pip.dto;

import com.qualiapproche.contexte.pip.enumeration.StatutExigence;
import jakarta.validation.constraints.NotNull;

public record ExigenceStatutSaisie(@NotNull StatutExigence statut, String motif) { }
