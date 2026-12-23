package com.qualiapproche.contexte.dto;

import com.qualiapproche.contexte.enumeration.SensInfluence;
import com.qualiapproche.contexte.enumeration.TypeEnjeu;

import java.util.UUID;

/**
 * Ce que l'utilisateur corrige à la proposition avant de créer l'enjeu ; tout est facultatif.
 *
 * @param justificationType  exigée si le type n'est pas celui que propose la case (RG-ENJ-032)
 */
public record PromotionSaisie(String intitule, String description, TypeEnjeu type, String justificationType, UUID categorieId,
                              SensInfluence sens, Boolean confidentiel, String responsableId) {
}
