package com.qualiapproche.contexte.dto;

import com.qualiapproche.contexte.enumeration.StatutExigence;
import jakarta.validation.constraints.NotNull;

public record ExigenceStatutSaisie(@NotNull StatutExigence statut, String motif) { }
