package com.qualiapproche.contexte.dto;

import com.qualiapproche.contexte.enumeration.Horizon;
import com.qualiapproche.contexte.enumeration.OrigineEnjeu;
import com.qualiapproche.contexte.enumeration.SensInfluence;
import com.qualiapproche.contexte.enumeration.Tendance;
import com.qualiapproche.contexte.enumeration.TypeEnjeu;

import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;

/**
 * La fiche telle que l'écran l'envoie, entière : un champ absent est vidé.
 *
 * @param entiteIds  les entités concernées ; aucune : l'organisme entier
 * @param repereIds  orientations stratégiques et résultats attendus confondus
 */
public record EnjeuSaisie(String intitule, String description, TypeEnjeu type, UUID categorieId, UUID sousCategorieId,
                          SensInfluence sens, OrigineEnjeu origine, String originePrecision, LocalDate dateIdentification,
                          Horizon horizon, Tendance tendance, Boolean lieClimat, String lieClimatExplication,
                          Boolean confidentiel, String influence, Set<UUID> entiteIds, Set<UUID> processusIds,
                          Set<UUID> repereIds, String responsableId, String surveillantId, String modalitesSurveillance,
                          Integer frequenceMois) {
}
