package com.qualiapproche.contexte.dto;

import java.time.LocalDateTime;
import java.util.List;

/** Un état successif de la fiche : qui l'a changée, quand, et quoi. */
public record VersionDto(int numero, LocalDateTime date, String auteurNom, List<String> champs) {
}
