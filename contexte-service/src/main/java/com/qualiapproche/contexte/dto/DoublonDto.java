package com.qualiapproche.contexte.dto;

import com.qualiapproche.contexte.enumeration.StatutEnjeu;

import java.util.UUID;

/** Un enjeu déjà au registre dont l'intitulé ressemble à celui qu'on saisit. */
public record DoublonDto(UUID id, String reference, String intitule, StatutEnjeu statut, boolean archive, double similarite) {
}
