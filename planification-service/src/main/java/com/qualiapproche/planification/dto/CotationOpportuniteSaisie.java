package com.qualiapproche.planification.dto;

/** Attractivité et faisabilité sur l'échelle de 1 à 5. */
public record CotationOpportuniteSaisie(Integer attractivite, Integer faisabilite, String commentaire) {
}
