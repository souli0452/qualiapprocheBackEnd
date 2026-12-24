package com.qualiapproche.contexte.dto;

/** L'activité d'un mois du registre ({@code AAAA-MM}). */
public record MoisDto(String mois, long crees, long devenusPertinents, long devenusNonPertinents, long archives) {
}
