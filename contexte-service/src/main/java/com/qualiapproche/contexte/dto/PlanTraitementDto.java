package com.qualiapproche.contexte.dto;

import com.qualiapproche.contexte.enumeration.StrategieReponse;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Le plan de traitement d'un enjeu ; sans stratégie choisie, seuls les manquants sont remplis.
 *
 * @param strategieInhabituelle la stratégie ne va pas avec la nature de l'influence : elle se justifie (RG-ENJ-152)
 * @param arbitrageBudget       le budget dépasse le seuil : la direction aura à trancher (RG-ENJ-162)
 */
public record PlanTraitementDto(UUID enjeuId, StrategieReponse strategie, String strategieLibelle, boolean strategieInhabituelle,
                                String justificationStrategie, String objectif, String critereEfficacite, BigDecimal valeurCible,
                                String unite, LocalDate dateEvaluationPrevue, int nbBoucles, BigDecimal budgetEstime,
                                BigDecimal budgetConsomme, boolean arbitrageBudget, int avancement, long actionsEnRetard,
                                List<ActionEnjeuDto> actions, List<EvaluationEfficaciteDto> evaluations, List<String> manquants,
                                boolean modifiable, boolean evaluable) {
}
