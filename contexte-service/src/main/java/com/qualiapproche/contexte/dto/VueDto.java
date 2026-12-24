package com.qualiapproche.contexte.dto;

import java.util.UUID;

public record VueDto(UUID id, String nom, FiltreEnjeux filtres) {
}
