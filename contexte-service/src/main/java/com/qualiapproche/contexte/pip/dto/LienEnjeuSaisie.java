package com.qualiapproche.contexte.pip.dto;

import com.qualiapproche.contexte.pip.enumeration.NatureLienEnjeu;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record LienEnjeuSaisie(
        @NotNull UUID partieInteresseeId,
        @NotNull UUID enjeuId,
        String enjeuLibelle,
        String enjeuCategorie,
        @NotNull NatureLienEnjeu nature,
        String impact) {
}
