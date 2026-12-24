package com.qualiapproche.contexte.dto;

import java.util.List;

/** Ce qui distingue deux versions d'une fiche ; vide si rien ne les distingue. */
public record ComparaisonDto(VersionDto de, VersionDto vers, List<EcartDto> ecarts) {
}
