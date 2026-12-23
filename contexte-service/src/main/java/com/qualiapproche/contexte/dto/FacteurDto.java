package com.qualiapproche.contexte.dto;

import com.qualiapproche.contexte.enumeration.Dimension;
import com.qualiapproche.contexte.enumeration.Horizon;
import com.qualiapproche.contexte.enumeration.SensInfluence;

import java.util.UUID;

public record FacteurDto(UUID id, String code, String referenceComplete, Dimension dimension, String libelle, String description,
                         SensInfluence sens, Horizon horizon, Integer niveau, UUID enjeuId, String enjeuReference) {
}
